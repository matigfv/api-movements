package api.movements.shared.security;

import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.StringUtils;
import api.movements.shared.websocket.WebSocketTopics;
import api.movements.shared.exception.PermissionDeniedException;
import api.movements.application.identity.UserService;
import api.movements.application.identity.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String USER_ID_SESSION_ATTR = "userId";

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    private final UserService userService;
    private final WorkspaceQueryService workspaceQueryService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            authenticate(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            authorizeSubscription(accessor);
        }

        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if (!Strings.CI.startsWith(authHeader, BEARER_PREFIX)) {
            log.warn("Conexión WebSocket rechazada: sin header Authorization");
            throw new MessagingException("Falta autenticación");
        }

        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(StringUtils.substring(authHeader, BEARER_PREFIX.length()));
        } catch (JwtException e) {
            log.warn("Conexión WebSocket rechazada: token inválido ({})", e.getMessage());
            throw new MessagingException("Token inválido", e);
        }

        AbstractAuthenticationToken authentication = jwtAuthenticationConverter.convert(jwt);
        accessor.setUser(authentication);

        withAuthentication(authentication, () -> {
            Long userId = userService.getMe().id();
            Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
            if (sessionAttributes != null) {
                sessionAttributes.put(USER_ID_SESSION_ATTR, userId);
            }
        });
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        Authentication user = (Authentication) accessor.getUser();
        String destination = accessor.getDestination();

        if (user == null || destination == null) {
            log.warn("SUBSCRIBE rechazado: sesión no autenticada o sin destino");
            throw new MessagingException("No autorizado");
        }

        String workspaceMatch = firstGroupMatch(WebSocketTopics.WORKSPACE_SCOPED, destination);
        if (workspaceMatch != null) {
            authorizeWorkspaceTopic(accessor, user, destination, Long.parseLong(workspaceMatch));
            return;
        }

        String emailMatch = firstGroupMatch(WebSocketTopics.EMAIL_SCOPED, destination);
        if (emailMatch != null) {
            if (!Strings.CI.equals(emailMatch, user.getName())) {
                log.warn("SUBSCRIBE rechazado: '{}' intentó suscribirse a un topic de otro usuario ({})",
                        user.getName(), destination);
                throw new MessagingException("No autorizado");
            }
            return;
        }

        Matcher subjectMatcher = WebSocketTopics.SUBJECT_SCOPED.matcher(destination);
        if (subjectMatcher.matches()) {
            String callerSubject = user instanceof JwtAuthenticationToken jwtAuth ? jwtAuth.getToken().getSubject() : null;
            if (callerSubject == null || !callerSubject.equals(subjectMatcher.group(1))) {
                log.warn("SUBSCRIBE rechazado: '{}' intentó suscribirse al topic default de otro usuario ({})",
                        user.getName(), destination);
                throw new MessagingException("No autorizado");
            }
            return;
        }

        log.warn("SUBSCRIBE rechazado: destino desconocido '{}'", destination);
        throw new MessagingException("Destino no reconocido");
    }

    private void authorizeWorkspaceTopic(StompHeaderAccessor accessor, Authentication user, String destination, Long workspaceId) {
        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        Long userId = sessionAttributes != null ? (Long) sessionAttributes.get(USER_ID_SESSION_ATTR) : null;
        if (userId == null) {
            log.warn("SUBSCRIBE rechazado: sesión sin userId resuelto");
            throw new MessagingException("No autorizado");
        }

        withAuthentication(user, () -> {
            try {
                workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId);
            } catch (PermissionDeniedException e) {
                log.warn("SUBSCRIBE rechazado: '{}' no pertenece al workspace {} ({})", user.getName(), workspaceId, destination);
                throw new MessagingException("No autorizado", e);
            }
        });
    }

    private void withAuthentication(Authentication authentication, Runnable action) {
        var previous = SecurityContextHolder.getContext().getAuthentication();
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            action.run();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(previous);
        }
    }

    @Nullable
    private String firstGroupMatch(List<Pattern> patterns, String destination) {
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(destination);
            if (matcher.matches()) {
                return matcher.group(1);
            }
        }
        return null;
    }
}

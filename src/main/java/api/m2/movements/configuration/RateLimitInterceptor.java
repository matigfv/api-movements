package api.m2.movements.configuration;

import api.m2.movements.exceptions.RateLimitExceededException;
import api.m2.movements.services.ratelimit.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final int MAX_REQUESTS_PER_WINDOW = 200;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RateLimiterService rateLimiterService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return true;
        }

        String key = "rate-limit:http:" + authentication.getName();
        if (!rateLimiterService.tryAcquire(key, MAX_REQUESTS_PER_WINDOW, WINDOW)) {
            throw new RateLimitExceededException("Demasiadas solicitudes. Probá de nuevo en un momento.");
        }

        return true;
    }
}

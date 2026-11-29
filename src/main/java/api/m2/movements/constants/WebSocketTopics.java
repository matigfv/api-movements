package api.m2.movements.constants;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Constantes para los topics de WebSocket STOMP.
 * Centraliza todas las rutas de publicación para evitar strings hardcodeados.
 *
 * <p>También declara, junto a los builders, qué patrones de SUBSCRIBE se aceptan y por quién están
 * direccionados ({@link #WORKSPACE_SCOPED}, {@link #EMAIL_SCOPED}, {@link #SUBJECT_SCOPED}): un topic
 * nuevo se agrega acá — builder y patrón en el mismo archivo — y {@code StompAuthChannelInterceptor}
 * lo toma sin cambios. Lo que no coincida con ninguno se rechaza.
 */
public final class WebSocketTopics {

    public static final String MOVEMENTS = "/topic/movimientos";
    public static final String SERVICES = "/topic/servicios";
    public static final String WORKSPACES = "/topic/workspace";
    public static final String CATEGORIES = "/topic/categories";
    public static final String NOTIFICATIONS = "/topic/notifications";
    public static final String INVITATIONS = "/topic/invitations";
    public static final String MEMBERSHIP = "/topic/membership";

    public static final String NEW = "/new";
    public static final String UPDATE = "/update";
    public static final String DELETE = "/delete";
    public static final String REMOVE = "/remove";
    public static final String DEFAULT = "/default";
    private static final String MEMBERS = "/members";

    /** Topics direccionados por id de workspace: requieren ser miembro de ese workspace. */
    public static final List<Pattern> WORKSPACE_SCOPED = List.of(
            workspacePattern(MOVEMENTS, NEW, DELETE),
            workspacePattern(SERVICES, NEW, UPDATE, REMOVE),
            workspacePattern(WORKSPACES, MEMBERS + UPDATE),
            workspacePattern(CATEGORIES, UPDATE),
            workspacePattern(NOTIFICATIONS, NEW)
    );

    /**
     * Topics direccionados por email del destinatario: el email debe ser el del propio usuario.
     * Sin {@code (?i)} acá porque el interceptor compara los emails sin distinguir mayúsculas.
     */
    public static final List<Pattern> EMAIL_SCOPED = List.of(
            Pattern.compile("^" + INVITATIONS + "/([^/]+)" + NEW + "$"),
            Pattern.compile("^" + MEMBERSHIP + "/([^/]+)" + REMOVE + "$")
    );

    /** Único topic direccionado por el subject de Keycloak (ver {@link #workspacesDefault}). */
    public static final Pattern SUBJECT_SCOPED = Pattern.compile("^" + WORKSPACES + DEFAULT + "/([^/]+)$");

    private WebSocketTopics() {
    }

    private static Pattern workspacePattern(String prefix, String... suffixes) {
        var alternatives = String.join("|", Arrays.stream(suffixes)
                .map(suffix -> suffix.startsWith("/") ? suffix.substring(1) : suffix)
                .toList());
        return Pattern.compile("^" + prefix + "/(\\d+)/(" + alternatives + ")$");
    }

    /**
     * Construye el topic para nuevos movimientos de un workspace.
     */
    public static String movementsNew(Long workspaceId) {
        return MOVEMENTS + "/" + workspaceId + NEW;
    }

    /**
     * Construye el topic para movimientos eliminados de un workspace.
     */
    public static String movementsDelete(Long workspaceId) {
        return MOVEMENTS + "/" + workspaceId + DELETE;
    }

    /**
     * Construye el topic para nuevos servicios de un workspace.
     */
    public static String servicesNew(Long workspaceId) {
        return SERVICES + "/" + workspaceId + NEW;
    }

    /**
     * Construye el topic para servicios actualizados de un workspace.
     */
    public static String servicesUpdate(Long workspaceId) {
        return SERVICES + "/" + workspaceId + UPDATE;
    }

    /**
     * Construye el topic para servicios eliminados de un workspace.
     */
    public static String servicesRemove(Long workspaceId) {
        return SERVICES + "/" + workspaceId + REMOVE;
    }

    /**
     * Construye el topic para cambio de workspace por defecto.
     * Usa el Keycloak subject (UUID string), no el userId.
     */
    public static String workspacesDefault(String keycloakSubject) {
        return WORKSPACES + DEFAULT + "/" + keycloakSubject;
    }

    /**
     * Construye el topic para categorías actualizadas de un workspace.
     */
    public static String categoriesUpdate(Long workspaceId) {
        return CATEGORIES + "/" + workspaceId + UPDATE;
    }

    /**
     * Construye el topic para nuevas notificaciones de un workspace.
     */
    public static String notificationsNew(Long workspaceId) {
        return NOTIFICATIONS + "/" + workspaceId + NEW;
    }

    /**
     * Construye el topic para invitaciones recibidas por un usuario, direccionado por email
     * (el "name" del principal autenticado, igual que en el resto del backend) ya que el
     * evento que llega desde api-identity no incluye el subject de Keycloak del invitado.
     */
    public static String invitationsNew(String invitedUserEmail) {
        return INVITATIONS + "/" + invitedUserEmail + NEW;
    }

    /**
     * Construye el topic de "me sacaron de un workspace", direccionado por email igual que
     * {@link #invitationsNew}.
     */
    public static String membershipRemoved(String removedUserEmail) {
        return MEMBERSHIP + "/" + removedUserEmail + REMOVE;
    }

    /**
     * Construye el topic de "cambió la membresía de este workspace" (alguien se sumó), para que
     * todos los que lo tienen abierto refresquen la lista de miembros.
     */
    public static String workspaceMembersUpdate(Long workspaceId) {
        return WORKSPACES + "/" + workspaceId + MEMBERS + UPDATE;
    }
}

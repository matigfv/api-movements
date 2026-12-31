package api.movements.shared.websocket;

import org.apache.commons.lang3.Strings;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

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

    public static final List<Pattern> WORKSPACE_SCOPED = List.of(
            workspacePattern(MOVEMENTS, NEW, DELETE),
            workspacePattern(SERVICES, NEW, UPDATE, REMOVE),
            workspacePattern(WORKSPACES, MEMBERS + UPDATE),
            workspacePattern(CATEGORIES, UPDATE),
            workspacePattern(NOTIFICATIONS, NEW)
    );

    public static final List<Pattern> EMAIL_SCOPED = List.of(
            Pattern.compile("^" + INVITATIONS + "/([^/]+)" + NEW + "$"),
            Pattern.compile("^" + MEMBERSHIP + "/([^/]+)" + REMOVE + "$")
    );

    public static final Pattern SUBJECT_SCOPED = Pattern.compile("^" + WORKSPACES + DEFAULT + "/([^/]+)$");

    private WebSocketTopics() {
    }

    private static Pattern workspacePattern(String prefix, String... suffixes) {
        var alternatives = String.join("|", Arrays.stream(suffixes)
                .map(suffix -> Strings.CS.removeStart(suffix, "/"))
                .toList());
        return Pattern.compile("^" + prefix + "/(\\d+)/(" + alternatives + ")$");
    }

    public static String movementsNew(Long workspaceId) {
        return MOVEMENTS + "/" + workspaceId + NEW;
    }

    public static String movementsDelete(Long workspaceId) {
        return MOVEMENTS + "/" + workspaceId + DELETE;
    }

    public static String servicesNew(Long workspaceId) {
        return SERVICES + "/" + workspaceId + NEW;
    }

    public static String servicesUpdate(Long workspaceId) {
        return SERVICES + "/" + workspaceId + UPDATE;
    }

    public static String servicesRemove(Long workspaceId) {
        return SERVICES + "/" + workspaceId + REMOVE;
    }

    public static String workspacesDefault(String keycloakSubject) {
        return WORKSPACES + DEFAULT + "/" + keycloakSubject;
    }

    public static String categoriesUpdate(Long workspaceId) {
        return CATEGORIES + "/" + workspaceId + UPDATE;
    }

    public static String notificationsNew(Long workspaceId) {
        return NOTIFICATIONS + "/" + workspaceId + NEW;
    }

    public static String invitationsNew(String invitedUserEmail) {
        return INVITATIONS + "/" + invitedUserEmail + NEW;
    }

    public static String membershipRemoved(String removedUserEmail) {
        return MEMBERSHIP + "/" + removedUserEmail + REMOVE;
    }

    public static String workspaceMembersUpdate(Long workspaceId) {
        return WORKSPACES + "/" + workspaceId + MEMBERS + UPDATE;
    }
}

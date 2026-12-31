package api.movements.dto.notifications;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import api.movements.domain.notifications.NotificationSeverity;

import java.time.LocalDateTime;

@RegisterReflectionForBinding
@Builder
public record NotificationRecord(String id,
                                  String title,
                                  String message,
                                  NotificationSeverity severity,
                                  LocalDateTime createdAt) {
}

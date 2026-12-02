package api.m2.movements.dto.notifications;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import api.m2.movements.domain.notifications.NotificationSeverity;

import java.time.LocalDateTime;

@RegisterReflectionForBinding
@Builder
public record NotificationRecord(String id,
                                  String title,
                                  String message,
                                  NotificationSeverity severity,
                                  LocalDateTime createdAt) {
}

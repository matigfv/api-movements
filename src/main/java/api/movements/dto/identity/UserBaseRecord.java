package api.movements.dto.identity;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
@Builder
public record UserBaseRecord(String givenName, Long id) {
}

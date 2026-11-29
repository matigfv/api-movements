package api.m2.movements.records.identity;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@RegisterReflectionForBinding
public record UserBaseRecord(String givenName, Long id) {
}

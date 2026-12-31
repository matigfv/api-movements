package api.movements.dto.keep;

import lombok.Builder;
@Builder
public record KeepFile(Long id, String name) {
}

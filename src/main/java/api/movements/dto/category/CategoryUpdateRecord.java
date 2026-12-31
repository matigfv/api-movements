package api.movements.dto.category;

import lombok.Builder;
@Builder
public record CategoryUpdateRecord(Long id, String description) {
}

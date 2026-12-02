package api.m2.movements.records.categories;

import lombok.Builder;
@Builder
public record CategoryUpdateRecord(Long id, String description) {
}

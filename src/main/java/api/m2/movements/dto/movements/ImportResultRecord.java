package api.m2.movements.dto.movements;

import lombok.Builder;
@Builder
public record ImportResultRecord(int imported, int duplicated) {
}

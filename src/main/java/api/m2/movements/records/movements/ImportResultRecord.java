package api.m2.movements.records.movements;

import lombok.Builder;
@Builder
public record ImportResultRecord(int imported, int duplicated) {
}

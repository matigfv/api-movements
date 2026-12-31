package api.movements.dto.identity;

import lombok.Builder;

@Builder
public record ServiceHeartbeat(String name, String version, boolean healthy) {
}

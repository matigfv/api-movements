package api.movements.dto.keep;

import lombok.Builder;
@Builder
public record ExportedReport(String name, String folder) {
}

package api.movements.dto.keep;

import lombok.Builder;
import java.util.List;

@Builder
public record KeepConnectionStatus(boolean connected, List<KeepFolder> folders) {
}

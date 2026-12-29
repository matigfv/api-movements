package api.m2.movements.dto.keep;

import java.util.List;

public record KeepConnectionStatus(boolean connected, List<KeepFolder> folders) {
}

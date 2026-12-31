package api.movements.dto.keep;

import lombok.Builder;
@Builder
public record KeepFolder(Long folderId, String name, String permission) {
}

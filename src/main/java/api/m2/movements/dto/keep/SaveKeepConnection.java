package api.m2.movements.dto.keep;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SaveKeepConnection(@NotNull Long workspaceId, @NotBlank @Size(max = 100)
                                 @Pattern(regexp = "\\s*[\\x21-\\x7E]+\\s*", message = "formato inválido") String apiKey) {
}

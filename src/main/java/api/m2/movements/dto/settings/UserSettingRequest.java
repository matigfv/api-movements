package api.m2.movements.dto.settings;

import jakarta.validation.constraints.NotNull;

public record UserSettingRequest(
        @NotNull(message = "El valor es requerido")
        Long value) {
}

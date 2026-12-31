package api.movements.shared.exception;

import lombok.Builder;
@Builder
public record ErrorResponse(String statusCode, String title, String detail) {
}

package api.m2.movements.exceptions;

import lombok.Builder;
@Builder
public record ErrorResponse(String statusCode, String title, String detail) {
}

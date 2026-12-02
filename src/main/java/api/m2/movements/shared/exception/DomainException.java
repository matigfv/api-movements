package api.m2.movements.shared.exception;

public sealed class DomainException extends RuntimeException
        permits BusinessException, EntityAlreadyExistsException, EntityNotFoundException,
        ExchangeRateNotFoundException, PermissionDeniedException, ServiceException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}

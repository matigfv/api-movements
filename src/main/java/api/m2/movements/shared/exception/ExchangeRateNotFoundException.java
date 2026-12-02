package api.m2.movements.shared.exception;

public final class ExchangeRateNotFoundException extends DomainException {

    public ExchangeRateNotFoundException(String message) {
        super(message);
    }

    public ExchangeRateNotFoundException(String symbol, String date, Throwable cause) {
        super(String.format("No se pudo obtener la tasa de cambio para %s en %s", symbol, date), cause);
    }
}

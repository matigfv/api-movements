package api.m2.movements.services.currencies;

import api.m2.movements.records.currencies.ExchangeRateRecord;

import java.time.LocalDate;
import java.util.List;

/**
 * Puerto de salida: de dónde salen las cotizaciones. El dominio depende de esta interfaz, no del
 * proveedor concreto (hoy Frankfurter, ver {@code FrankfurterExchangeRateSource}); cambiar de
 * proveedor es escribir otro adaptador, sin tocar {@link ExchangeRateService}.
 */
public interface ExchangeRateSource {

    List<ExchangeRateRecord> latest(String base, String quotes);

    /** Cotizaciones publicadas exactamente en {@code date}; vacío si ese día no hay datos. */
    List<ExchangeRateRecord> onDate(String base, String quotes, LocalDate date);

    List<ExchangeRateRecord> between(String base, String quotes, LocalDate from, LocalDate to);
}

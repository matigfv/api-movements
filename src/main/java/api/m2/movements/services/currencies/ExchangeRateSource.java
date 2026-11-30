package api.m2.movements.services.currencies;

import api.m2.movements.records.currencies.ExchangeRateRecord;

import java.time.LocalDate;
import java.util.List;

public interface ExchangeRateSource {

    List<ExchangeRateRecord> latest(String base, String quotes);

    List<ExchangeRateRecord> onDate(String base, String quotes, LocalDate date);

    List<ExchangeRateRecord> between(String base, String quotes, LocalDate from, LocalDate to);
}

package api.m2.movements.clients.rates;

import api.m2.movements.records.currencies.ExchangeRateRecord;
import api.m2.movements.services.currencies.ExchangeRateSource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FrankfurterExchangeRateSource implements ExchangeRateSource {

    private final FrankfurterClient frankfurterClient;

    @Override
    public List<ExchangeRateRecord> latest(String base, String quotes) {
        return frankfurterClient.getRates(base, quotes);
    }

    @Override
    public List<ExchangeRateRecord> onDate(String base, String quotes, LocalDate date) {
        var day = date.toString();
        return frankfurterClient.getRatesOnDate(base, quotes, day, day);
    }

    @Override
    public List<ExchangeRateRecord> between(String base, String quotes, LocalDate from, LocalDate to) {
        return frankfurterClient.getRatesByDateRange(base, quotes, from, to);
    }
}

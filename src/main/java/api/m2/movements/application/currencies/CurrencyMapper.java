package api.m2.movements.application.currencies;

import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.dto.currencies.CurrencyRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CurrencyMapper {
    List<CurrencyRecord> toRecordList(List<Currency> all);
    CurrencyRecord toRecord(Currency currency);
}

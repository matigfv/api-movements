package api.movements.application.banks;

import api.movements.domain.banks.Bank;
import api.movements.dto.banks.BankRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BankMapper {
    BankRecord toRecord(Bank bank);
}


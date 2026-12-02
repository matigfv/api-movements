package api.m2.movements.application.banks;

import api.m2.movements.domain.banks.Bank;
import api.m2.movements.dto.banks.BankRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BankMapper {
    BankRecord toRecord(Bank bank);
}


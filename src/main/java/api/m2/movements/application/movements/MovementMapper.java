package api.m2.movements.application.movements;

import api.m2.movements.application.category.WorkspaceCategoryMapper;
import api.m2.movements.application.currencies.CurrencyMapper;

import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.dto.movements.MovementToUpdate;
import api.m2.movements.dto.movements.MovementRecord;
import api.m2.movements.dto.movements.MovementToAdd;
import org.mapstruct.AfterMapping;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import java.util.List;

@Mapper(componentModel = "spring", uses = {WorkspaceCategoryMapper.class,
        CurrencyMapper.class},
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface MovementMapper {

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "currency", ignore = true)
    @Mapping(target = "categories", ignore = true)
    @Mapping(target = "workspaceId", ignore = true)
    @Mapping(target = "bank", ignore = true)
    @Mapping(target = "cuotaActual", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.SET_TO_NULL)
    @Mapping(target = "cuotasTotales", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.SET_TO_NULL)
    void updateMovement(MovementToUpdate changesToMovement, @MappingTarget Movement movement);

    @AfterMapping
    default void clearLastCreditPaymentWhenLeavingCredito(MovementToUpdate dto, @MappingTarget Movement movement) {
        if (dto.type() != null && movement.getType() != MovementType.CREDITO) {
            movement.setLastCreditPayment(null);
        }
    }

    @Mapping(target = "bank", source = "movement.bank.description")
    @Mapping(target = "metadata", ignore = true)
    @Mapping(target = "items", ignore = true)
    MovementRecord toRecord(Movement movement);

    @Mapping(target = "currency", ignore = true)
    @Mapping(target = "categories", ignore = true)
    @Mapping(target = "workspaceId", ignore = true)
    @Mapping(target = "bank", ignore = true)
    @Mapping(target = "type", source = "type")
    @Mapping(target = "lastCreditPayment", ignore = true)
    Movement toEntity(MovementToAdd movementToAdd);

    List<MovementRecord> toRecord(List<Movement> movement);

}


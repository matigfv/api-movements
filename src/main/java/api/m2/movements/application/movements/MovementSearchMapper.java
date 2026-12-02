package api.m2.movements.application.movements;

import api.m2.movements.domain.movements.MovementSearchCriteria;
import api.m2.movements.dto.movements.MovementSearchFilterRecord;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface MovementSearchMapper {
    MovementSearchCriteria toCriteria(MovementSearchFilterRecord filter);
}

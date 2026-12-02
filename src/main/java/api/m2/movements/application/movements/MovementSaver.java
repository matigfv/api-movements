package api.m2.movements.application.movements;

import api.m2.movements.dto.movements.MovementRecord;
import api.m2.movements.dto.movements.MovementToAdd;
import jakarta.validation.Valid;

public interface MovementSaver {

    MovementRecord saveMovement(@Valid MovementToAdd dto, Long workspaceId, Long ownerId);
}

package api.m2.movements.services.movements;

import api.m2.movements.records.movements.MovementRecord;
import api.m2.movements.records.movements.MovementToAdd;
import jakarta.validation.Valid;

public interface MovementSaver {

    MovementRecord saveMovement(@Valid MovementToAdd dto, Long workspaceId, Long ownerId);
}

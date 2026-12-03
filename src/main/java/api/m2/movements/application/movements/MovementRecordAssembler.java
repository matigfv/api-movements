package api.m2.movements.application.movements;

import lombok.Builder;
import api.m2.movements.dto.identity.UserBaseRecord;
import api.m2.movements.domain.movements.Movement;
import api.m2.movements.domain.movements.MovementType;
import api.m2.movements.dto.movements.MovementItemDto;
import api.m2.movements.dto.movements.MovementRecord;
import api.m2.movements.dto.identity.WorkspaceBaseRecord;
import api.m2.movements.application.identity.UserService;
import api.m2.movements.application.identity.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class MovementRecordAssembler {

    private final MovementMapper movementMapper;
    private final WorkspaceQueryService workspaceQueryService;
    private final UserService userService;

    @Builder
    public record Context(WorkspaceBaseRecord workspace, Map<Long, String> ownerNamesById) {
    }

    public Context contextFor(Long workspaceId, Collection<Movement> movements) {
        var workspace = WorkspaceBaseRecord.builder()
                .id(workspaceId)
                .name(workspaceQueryService.findWorkspaceNameById(workspaceId))
                .build();
        var ownerIds = movements.stream().map(Movement::getOwnerId).distinct().toList();
        return Context.builder()
                .workspace(workspace)
                .ownerNamesById(userService.getUserNamesByIds(ownerIds))
                .build();
    }

    public Context contextWithoutIdentity(Long workspaceId) {
        return Context.builder()
                .workspace(WorkspaceBaseRecord.builder().id(workspaceId).build())
                .ownerNamesById(Map.of())
                .build();
    }

    public MovementRecord assemble(Movement movement, Context context, List<MovementItemDto> items) {
        var baseRecord = movementMapper.toRecord(movement);
        var metadata = MovementRecord.Metadata.builder()
                .owner(UserBaseRecord.builder()
                        .givenName(context.ownerNamesById().get(movement.getOwnerId()))
                        .id(movement.getOwnerId())
                        .build())
                .workspace(context.workspace())
                .exchangeRate(movement.getExchangeRate())
                .build();
        return MovementRecord.builder()
                .id(baseRecord.id())
                .amount(baseRecord.amount())
                .description(baseRecord.description())
                .date(baseRecord.date())
                .createdAt(baseRecord.createdAt())
                .updatedAt(baseRecord.updatedAt())
                .categories(baseRecord.categories())
                .currency(baseRecord.currency())
                .bank(baseRecord.bank())
                .type(baseRecord.type())
                .cuotaActual(baseRecord.cuotaActual())
                .cuotasTotales(baseRecord.cuotasTotales())
                .lastCreditPayment(baseRecord.lastCreditPayment())
                .metadata(metadata)
                .items(items)
                .statementClosing(this.statementClosingOf(movement))
                .build();
    }

    private LocalDate statementClosingOf(Movement movement) {
        if (movement.getType() != MovementType.CREDITO || movement.getCreditCycle() == null) {
            return null;
        }
        return movement.getCreditCycle().closingDate(movement.getDate());
    }
}

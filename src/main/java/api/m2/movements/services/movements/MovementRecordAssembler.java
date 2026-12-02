package api.m2.movements.services.movements;

import lombok.Builder;
import api.m2.movements.records.identity.UserBaseRecord;
import api.m2.movements.entities.WorkspaceCategory;
import api.m2.movements.entities.movements.Movement;
import api.m2.movements.enums.MovementType;
import api.m2.movements.mappers.CategoryMapper;
import api.m2.movements.mappers.MovementMapper;
import api.m2.movements.records.movements.MovementItemDto;
import api.m2.movements.records.movements.MovementRecord;
import api.m2.movements.records.workspaces.WorkspaceBaseRecord;
import api.m2.movements.repositories.WorkspaceCategoryRepository;
import api.m2.movements.services.user.UserService;
import api.m2.movements.services.workspaces.WorkspaceQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class MovementRecordAssembler {

    private final MovementMapper movementMapper;
    private final CategoryMapper categoryMapper;
    private final WorkspaceCategoryRepository workspaceCategoryRepository;
    private final WorkspaceQueryService workspaceQueryService;
    private final UserService userService;

    @Builder
    public record Context(WorkspaceBaseRecord workspace, Map<Long, String> ownerNamesById,
                          Map<Long, WorkspaceCategory> iconsByCategoryId) {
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
                .iconsByCategoryId(this.iconsOf(workspaceId))
                .build();
    }

    public Context contextWithoutIdentity(Long workspaceId) {
        return Context.builder()
                .workspace(WorkspaceBaseRecord.builder().id(workspaceId).build())
                .ownerNamesById(Map.of())
                .iconsByCategoryId(this.iconsOf(workspaceId))
                .build();
    }

    public MovementRecord assemble(Movement movement, Context context, List<MovementItemDto> items) {
        var baseRecord = movementMapper.toRecord(movement);
        var categories = movement.getCategories().stream()
                .map(category -> categoryMapper.toRecordWithIcons(
                        category, context.iconsByCategoryId().get(category.getId())))
                .toList();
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
                .categories(categories)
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

    private Map<Long, WorkspaceCategory> iconsOf(Long workspaceId) {
        return workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(workspaceId).stream()
                .collect(Collectors.toMap(wc -> wc.getCategory().getId(), wc -> wc));
    }
}

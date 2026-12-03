package api.m2.movements.application.category;

import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.domain.category.WorkspaceCategoryRepository;
import api.m2.movements.shared.exception.BusinessException;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.dto.category.CategoryMigrateRequest;
import api.m2.movements.domain.movements.MovementRepository;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryMigrateService {

    private final MovementRepository movementRepository;
    private final WorkspaceCategoryRepository workspaceCategoryRepository;
    private final WorkspaceContextService workspaceContextService;

    @Transactional
    public void migrateCategory(CategoryMigrateRequest request) {
        if (request.fromCategoryId().equals(request.toCategoryId())) {
            throw new BusinessException("fromCategoryId y toCategoryId no pueden ser iguales");
        }

        var workspaceId = workspaceContextService.getActiveWorkspaceId();

        var toCategory = this.findInWorkspace(request.toCategoryId(), workspaceId, "Categoría destino");
        var fromCategory = this.findInWorkspace(request.fromCategoryId(), workspaceId, "Categoría origen");

        var movements = movementRepository.findByWorkspaceIdAndCategoryId(
                workspaceId, request.fromCategoryId());

        movements.forEach(movement -> {
            movement.getCategories().remove(fromCategory);
            movement.getCategories().add(toCategory);
        });
        movementRepository.saveAll(movements);
    }

    private WorkspaceCategory findInWorkspace(Long id, Long workspaceId, String label) {
        return workspaceCategoryRepository.findById(id)
                .filter(category -> category.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new EntityNotFoundException(label + " no encontrada con id: " + id));
    }
}

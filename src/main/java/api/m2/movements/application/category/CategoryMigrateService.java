package api.m2.movements.application.category;

import api.m2.movements.shared.exception.BusinessException;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.dto.category.CategoryMigrateRequest;
import api.m2.movements.infrastructure.category.CategoryRepository;
import api.m2.movements.infrastructure.movements.MovementRepository;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryMigrateService {

    private final MovementRepository movementRepository;
    private final CategoryRepository categoryRepository;
    private final WorkspaceContextService workspaceContextService;

    @Transactional
    public void migrateCategory(CategoryMigrateRequest request) {
        if (request.fromCategoryId().equals(request.toCategoryId())) {
            throw new BusinessException("fromCategoryId y toCategoryId no pueden ser iguales");
        }

        var workspaceId = workspaceContextService.getActiveWorkspaceId();

        var toCategory = categoryRepository.findById(request.toCategoryId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Categoría destino no encontrada con id: " + request.toCategoryId()));
        var fromCategory = categoryRepository.findById(request.fromCategoryId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Categoría origen no encontrada con id: " + request.fromCategoryId()));

        var movements = movementRepository.findByWorkspaceIdAndCategoryId(
                workspaceId, request.fromCategoryId());

        movements.forEach(movement -> {
            movement.getCategories().remove(fromCategory);
            movement.getCategories().add(toCategory);
        });
        movementRepository.saveAll(movements);
    }
}

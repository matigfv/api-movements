package api.m2.movements.application.category;

import api.m2.movements.domain.category.DefaultCategory;
import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.shared.exception.BusinessException;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.shared.exception.PermissionDeniedException;
import api.m2.movements.dto.category.CategoryPatchRequest;
import api.m2.movements.dto.category.CategoryRecord;
import api.m2.movements.event.category.CategoryUpdatedEvent;
import api.m2.movements.domain.category.WorkspaceCategoryRepository;
import api.m2.movements.application.identity.WorkspaceContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceCategoryService {

    private final WorkspaceCategoryRepository workspaceCategoryRepository;
    private final WorkspaceCategoryAssociationService associationService;
    private final WorkspaceCategoryMapper workspaceCategoryMapper;
    private final WorkspaceContextService workspaceContextService;
    private final CategoryAddService categoryAddService;
    private final ApplicationEventPublisher eventPublisher;

    public List<CategoryRecord> getActiveCategories() {
        var workspaceId = workspaceContextService.getActiveWorkspaceId();
        return workspaceCategoryMapper.toRecordList(
                workspaceCategoryRepository.findByWorkspaceIdAndIsActiveTrue(workspaceId));
    }

    @Transactional
    public CategoryRecord addCategory(String description) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        return workspaceCategoryMapper.toRecord(associationService.addCategory(workspaceId, description));
    }

    @Transactional
    public void deleteCategory(Long workspaceCategoryId) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        var workspaceCategory = this.findInWorkspace(
                workspaceCategoryId, workspaceId, "No tenés permiso para eliminar esta categoría");

        if (!workspaceCategory.getCategory().isDeletable()) {
            throw new BusinessException("No se puede eliminar esta categoría");
        }

        workspaceCategory.setActive(false);
        workspaceCategoryRepository.save(workspaceCategory);
    }

    @Transactional
    public CategoryRecord updateCategory(Long workspaceCategoryId, CategoryPatchRequest request) {
        var workspaceId = workspaceContextService.getActiveWritableWorkspaceId();
        var workspaceCategory = this.findInWorkspace(
                workspaceCategoryId, workspaceId, "No tenés acceso a esta categoría");

        if (request.description() != null && !request.description().isBlank()) {
            this.rename(workspaceCategory, request.description());
        }
        if (request.iconName() != null) {
            workspaceCategory.setIconName(request.iconName());
        }
        if (request.iconColor() != null) {
            workspaceCategory.setIconColor(request.iconColor());
        }

        var savedWorkspaceCategory = workspaceCategoryRepository.save(workspaceCategory);
        var categoryRecord = workspaceCategoryMapper.toRecord(savedWorkspaceCategory);

        eventPublisher.publishEvent(CategoryUpdatedEvent.builder().category(categoryRecord).workspaceId(workspaceId).build());

        return categoryRecord;
    }

    private void rename(WorkspaceCategory workspaceCategory, String description) {
        var target = categoryAddService.addCategory(description);
        if (target.getId().equals(workspaceCategory.getCategory().getId())) {
            return;
        }
        var current = DefaultCategory.fromDescription(workspaceCategory.getDescription());
        if (current != null && !current.isDeletable()) {
            throw new BusinessException("No se puede renombrar esta categoría");
        }
        workspaceCategoryRepository
                .findByWorkspaceIdAndCategoryId(workspaceCategory.getWorkspaceId(), target.getId())
                .ifPresent(existing -> {
                    if (existing.isActive()) {
                        throw new BusinessException("Ya existe una categoría con ese nombre");
                    }
                    workspaceCategoryRepository.mergeInto(existing.getId(), workspaceCategory.getId());
                });
        workspaceCategory.setCategory(target);
    }

    private WorkspaceCategory findInWorkspace(Long workspaceCategoryId, Long workspaceId, String forbiddenMessage) {
        var workspaceCategory = workspaceCategoryRepository.findById(workspaceCategoryId)
                .orElseThrow(() -> new EntityNotFoundException("Categoría no encontrada"));

        if (!workspaceCategory.getWorkspaceId().equals(workspaceId)) {
            throw new PermissionDeniedException(forbiddenMessage);
        }
        return workspaceCategory;
    }
}

package api.m2.movements.application.category;

import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.domain.category.Category;
import api.m2.movements.domain.category.DefaultCategory;
import api.m2.movements.infrastructure.category.WorkspaceCategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceCategoryAssociationService {

    private final WorkspaceCategoryRepository workspaceCategoryRepository;
    private final CategoryAddService categoryAddService;

    @Transactional
    public WorkspaceCategory addCategory(Long workspaceId, String description) {
        var category = categoryAddService.addCategory(description);
        return this.ensureCategoryInWorkspace(workspaceId, category);
    }

    @Transactional
    public void addDefaultCategories(Long workspaceId) {
        Arrays.stream(DefaultCategory.values())
                .filter(defaultCategory -> defaultCategory != DefaultCategory.SIN_CATEGORIA)
                .forEach(defaultCategory -> this.addCategory(workspaceId, defaultCategory.getDescription()));
    }

    @Transactional
    public void addCategories(Long workspaceId, List<String> descriptions) {
        descriptions.forEach(description -> this.addCategory(workspaceId, description));
    }

    @Transactional
    public WorkspaceCategory ensureCategoryInWorkspace(Long workspaceId, Category category) {
        return workspaceCategoryRepository.findByWorkspaceIdAndCategoryId(workspaceId, category.getId())
                .map(existing -> {
                    if (!existing.isActive()) {
                        existing.setActive(true);
                        return workspaceCategoryRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> workspaceCategoryRepository.save(
                        WorkspaceCategory.builder()
                                .workspaceId(workspaceId)
                                .category(category)
                                .build()));
    }
}

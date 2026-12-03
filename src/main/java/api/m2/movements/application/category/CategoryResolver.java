package api.m2.movements.application.category;

import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.dto.category.CategoryUpdateRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class CategoryResolver {
    private final CategoryAddService categoryAddService;
    private final WorkspaceCategoryAssociationService associationService;

    public List<WorkspaceCategory> resolveAll(List<CategoryUpdateRecord> categories, Long workspaceId) {
        if (categories == null || categories.isEmpty()) {
            return List.of(this.resolveAndEnsureInWorkspace(categoryAddService.getDefaultCategory(), workspaceId));
        }
        return categories.stream()
                .map(category -> this.resolveAndEnsureInWorkspace(category.description(), workspaceId))
                .distinct()
                .toList();
    }

    private WorkspaceCategory resolveAndEnsureInWorkspace(String description, Long workspaceId) {
        var category = categoryAddService.addCategory(description);
        return associationService.ensureCategoryInWorkspace(workspaceId, category);
    }
}

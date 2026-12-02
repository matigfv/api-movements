package api.m2.movements.application.category;

import api.m2.movements.domain.category.Category;
import api.m2.movements.domain.category.WorkspaceCategory;
import api.m2.movements.dto.category.CategoryRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;
import java.util.Set;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CategoryMapper {
    CategoryRecord toRecord(Category category);

    List<CategoryRecord> toRecordList(Set<Category> categories);

    default CategoryRecord toRecordWithIcons(Category category, WorkspaceCategory workspaceCategory) {
        if (category == null) {
            return null;
        }

        return CategoryRecord.builder()
                .id(category.getId())
                .description(category.getDescription())
                .isActive(workspaceCategory != null && workspaceCategory.isActive())
                .isDeletable(category.isDeletable())
                .iconName(workspaceCategory != null ? workspaceCategory.getIconName() : "QuestionOutlined")
                .iconColor(workspaceCategory != null ? workspaceCategory.getIconColor() : "#d9d9d9")
                .build();
    }
}

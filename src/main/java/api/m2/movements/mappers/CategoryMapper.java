package api.m2.movements.mappers;

import api.m2.movements.entities.commons.Category;
import api.m2.movements.entities.WorkspaceCategory;
import api.m2.movements.records.categories.CategoryRecord;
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

        return new CategoryRecord(
                category.getId(),
                category.getDescription(),
                workspaceCategory != null && workspaceCategory.isActive(),
                category.isDeletable(),
                workspaceCategory != null ? workspaceCategory.getIconName() : "QuestionOutlined",
                workspaceCategory != null ? workspaceCategory.getIconColor() : "#d9d9d9"
        );
    }
}

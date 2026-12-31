package api.movements.application.category;

import api.movements.domain.category.Category;
import api.movements.dto.category.CategoryRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;


@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CategoryMapper {
    CategoryRecord toRecord(Category category);
}

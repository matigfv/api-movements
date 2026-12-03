package api.m2.movements.application.category;

import api.m2.movements.domain.category.Category;
import api.m2.movements.dto.category.CategoryRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;


@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CategoryMapper {
    CategoryRecord toRecord(Category category);
}

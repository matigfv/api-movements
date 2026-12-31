package api.movements.application.category;

import org.apache.commons.lang3.Strings;
import api.movements.domain.category.Category;
import api.movements.domain.category.DefaultCategory;
import api.movements.shared.exception.EntityNotFoundException;
import api.movements.dto.category.CategoryRecord;
import api.movements.domain.category.CategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class CategoryAddService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    public Category addCategory(String description) {
        final String normalized = this.normalize(description);

        return categoryRepository.findByDescription(normalized)
                .orElseGet(() -> categoryRepository.save(Category.builder()
                        .description(normalized)
                        .build()));
    }

    public CategoryRecord findCategoryByDescription(final String description) {
        return categoryMapper.toRecord(
                categoryRepository.findByDescription(this.normalize(description))
                        .orElseThrow(() -> new EntityNotFoundException(
                                "Category not found: " + description))
        );
    }

    public String getDefaultCategory() {
        return DefaultCategory.SIN_CATEGORIA.getDescription();
    }

    public CategoryRecord resolveDefaultCategory(String description) {
        if (StringUtils.isBlank(description)) {
            return this.findCategoryByDescription(DefaultCategory.SIN_CATEGORIA.getDescription());
        }

        String desc = StringUtils.toRootLowerCase(description);

        if (Stream.of("netflix", "hbo", "disney+").anyMatch(desc::contains)) {
            return this.findCategoryByDescription(DefaultCategory.STREAMING.getDescription());
        } else if (Strings.CS.contains(desc, "spotify")) {
            return this.findCategoryByDescription(DefaultCategory.SERVICIOS.getDescription());
        } else {
            return this.findCategoryByDescription(DefaultCategory.SIN_CATEGORIA.getDescription());
        }
    }

    private String normalize(String value) {
        return StringUtils.toRootUpperCase(StringUtils.trim(value));
    }
}

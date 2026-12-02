package api.m2.movements.domain.category;

import java.util.Optional;

public interface CategoryRepository {

    Optional<Category> findByDescription(String description);

    Optional<Category> findById(Long id);

    Category save(Category entity);
}

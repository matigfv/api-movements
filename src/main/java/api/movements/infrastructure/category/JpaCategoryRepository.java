package api.movements.infrastructure.category;

import api.movements.domain.category.Category;
import api.movements.domain.category.CategoryRepository;
import api.movements.infrastructure.category.datasource.jpa.CategoryJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaCategoryRepository implements CategoryRepository {

    private final CategoryJpaRepository jpa;

    @Override
    public Optional<Category> findByDescription(String description) {
        return this.jpa.findByDescription(description);
    }

    @Override
    public Optional<Category> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public Category save(Category entity) {
        return this.jpa.save(entity);
    }
}

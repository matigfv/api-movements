package api.m2.movements.infrastructure.category.datasource.jpa;

import api.m2.movements.domain.category.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CategoryJpaRepository extends JpaRepository<Category, Long> {
    Optional<Category> findByDescription(String description);
}

package api.m2.movements.infrastructure.income;

import api.m2.movements.domain.income.Income;
import api.m2.movements.domain.income.IncomeRepository;
import api.m2.movements.infrastructure.income.datasource.jpa.IncomeJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaIncomeRepository implements IncomeRepository {

    private final IncomeJpaRepository jpa;

    @Override
    public void delete(Income entity) {
        this.jpa.delete(entity);
    }

    @Override
    public List<Income> findAllByUserId(Long userId) {
        return this.jpa.findAllByUserId(userId);
    }

    @Override
    public Page<Income> findAllByWorkspaceId(Long workspaceId, Pageable pageable) {
        return this.jpa.findAllByWorkspaceId(workspaceId, pageable);
    }

    @Override
    public Optional<Income> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public Income save(Income entity) {
        return this.jpa.save(entity);
    }
}

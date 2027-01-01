package api.movements.infrastructure.movements;

import api.movements.domain.movements.CreditCycle;
import api.movements.domain.movements.Movement;
import api.movements.domain.movements.MovementRepository;
import api.movements.domain.movements.MovementSearchCriteria;
import api.movements.infrastructure.movements.datasource.jpa.MovementJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@RegisterReflectionForBinding(MovementSearchCriteria.class)
public class JpaMovementRepository implements MovementRepository {

    private final MovementJpaRepository jpa;

    @Override
    public Movement save(Movement movement) {
        return this.jpa.save(movement);
    }

    @Override
    public void flush() {
        this.jpa.flush();
    }

    @Override
    public List<Movement> saveAll(Iterable<Movement> movements) {
        return this.jpa.saveAll(movements);
    }

    @Override
    public Optional<Movement> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public void deleteById(Long id) {
        this.jpa.deleteById(id);
    }

    @Override
    public void deleteAll(Iterable<Movement> movements) {
        this.jpa.deleteAll(movements);
    }

    @Override
    public Optional<Movement> findByWorkspaceIdAndClientId(Long workspaceId, String clientId) {
        return this.jpa.findByWorkspaceIdAndClientId(workspaceId, clientId);
    }

    @Override
    public Page<Movement> getExpenseBy(List<Long> accountsId, MovementSearchCriteria filter, Pageable pageable) {
        return this.jpa.getExpenseBy(accountsId, filter, pageable);
    }

    @Override
    public Optional<Movement> findByDescriptionAndAccountAndMonth(String description, Long workspaceId, int year, int month) {
        return this.jpa.findByDescriptionAndAccountAndMonth(description, workspaceId, year, month);
    }

    @Override
    public boolean existsByWorkspaceId(Long workspaceId) {
        return this.jpa.existsByWorkspaceId(workspaceId);
    }

    @Override
    public List<Long> findDistinctWorkspaceIds() {
        return this.jpa.findDistinctWorkspaceIds();
    }

    @Override
    public List<Movement> findByWorkspaceIdAndCategoryId(Long workspaceId, Long categoryId) {
        return this.jpa.findByWorkspaceIdAndCategoryId(workspaceId, categoryId);
    }

    @Override
    public List<Movement> findNextPage(Long afterId, int size) {
        return this.jpa.findByIdGreaterThanOrderByIdAsc(afterId, PageRequest.ofSize(size));
    }

    @Override
    public List<Movement> findAllByExchangeRateIsNull() {
        return this.jpa.findAllByExchangeRateIsNull();
    }

    @Override
    public List<Movement> findByIdInFetchingCategories(List<Long> ids) {
        return this.jpa.findByIdInFetchingCategories(ids);
    }

    @Override
    public List<Movement> findCreditoMovementsWithPendingInstallments(int year, int month) {
        return this.jpa.findCreditoMovementsWithPendingInstallments(year, month);
    }

    @Override
    public List<Movement> findCreditoInstallmentsBetween(LocalDate from, LocalDate to) {
        return this.jpa.findCreditoInstallmentsBetween(from, to);
    }

    @Override
    public List<Movement> findIncomesByOwnerAndDescriptionBetween(Long ownerId, String description, LocalDate from, LocalDate to) {
        return this.jpa.findIncomesByOwnerAndDescriptionBetween(ownerId, description, from, to);
    }

    @Override
    public List<Movement> findByWorkspaceIdAndCategoryDescription(Long workspaceId, String categoryDescription) {
        return this.jpa.findByWorkspaceIdAndCategoryDescription(workspaceId, categoryDescription);
    }

    @Override
    public List<Movement> findByWorkspaceIdWithCategories(Long workspaceId) {
        return this.jpa.findByWorkspaceIdWithCategories(workspaceId);
    }

    @Override
    public List<Movement> findAllByOwnerId(Long ownerId) {
        return this.jpa.findAllByOwnerId(ownerId);
    }

    @Override
    public int updateCreditCycleByOwner(Long ownerId, CreditCycle cycle) {
        return this.jpa.updateCreditCycleByOwner(ownerId, cycle);
    }
}

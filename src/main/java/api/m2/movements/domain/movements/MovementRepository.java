package api.m2.movements.domain.movements;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MovementRepository {

    Movement save(Movement movement);

    List<Movement> saveAll(Iterable<Movement> movements);

    Optional<Movement> findById(Long id);

    void deleteById(Long id);

    void deleteAll(Iterable<Movement> movements);

    Optional<Movement> findByWorkspaceIdAndClientId(Long workspaceId, String clientId);

    Page<Movement> getExpenseBy(List<Long> accountsId, MovementSearchCriteria filter, Pageable pageable);

    Optional<Movement> findByDescriptionAndAccountAndMonth(String description, Long workspaceId, int year, int month);

    boolean existsByWorkspaceId(Long workspaceId);

    List<Long> findDistinctWorkspaceIds();

    List<Movement> findByWorkspaceIdAndCategoryId(Long workspaceId, Long categoryId);

    List<Movement> findAllByExchangeRateIsNull();

    List<Movement> findByIdInFetchingCategories(List<Long> ids);

    List<Movement> findCreditoMovementsWithPendingInstallments(int year, int month);

    List<Movement> findCreditoInstallmentsBetween(LocalDate from, LocalDate to);

    List<Movement> findIncomesByOwnerAndDescriptionBetween(Long ownerId, String description, LocalDate from, LocalDate to);

    List<Movement> findByWorkspaceIdAndDateBetween(Long workspaceId, LocalDate from, LocalDate to);

    List<Movement> findByWorkspaceIdAndCategoryDescription(Long workspaceId, String categoryDescription);

    List<Movement> findByWorkspaceIdWithCategories(Long workspaceId);

    List<Movement> findAllByOwnerId(Long ownerId);

    int updateCreditCycleByOwner(Long ownerId, CreditCycle cycle);
}

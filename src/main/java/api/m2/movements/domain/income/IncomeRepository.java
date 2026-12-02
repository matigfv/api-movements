package api.m2.movements.domain.income;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface IncomeRepository {

    void delete(Income entity);

    List<Income> findAllByUserId(Long userId);

    Page<Income> findAllByWorkspaceId(Long workspaceId, Pageable pageable);

    Optional<Income> findById(Long id);

    Income save(Income entity);
}

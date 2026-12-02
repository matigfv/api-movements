package api.m2.movements.infrastructure.banks.datasource.jpa;

import api.m2.movements.domain.banks.Bank;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BankJpaRepository extends JpaRepository<Bank, Long> {
    Optional<Bank> findByDescription(String description);

    List<Bank> findByDescriptionIn(Collection<String> descriptions);
}


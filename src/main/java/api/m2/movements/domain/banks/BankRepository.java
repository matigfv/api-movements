package api.m2.movements.domain.banks;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BankRepository {

    Optional<Bank> findByDescription(String description);

    List<Bank> findByDescriptionIn(Collection<String> descriptions);

    Optional<Bank> findById(Long id);

    Bank save(Bank entity);

    List<Bank> saveAll(Iterable<Bank> entities);
}

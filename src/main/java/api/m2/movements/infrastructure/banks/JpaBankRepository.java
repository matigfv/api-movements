package api.m2.movements.infrastructure.banks;

import api.m2.movements.domain.banks.Bank;
import api.m2.movements.domain.banks.BankRepository;
import api.m2.movements.infrastructure.banks.datasource.jpa.BankJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaBankRepository implements BankRepository {

    private final BankJpaRepository jpa;

    @Override
    public Optional<Bank> findByDescription(String description) {
        return this.jpa.findByDescription(description);
    }

    @Override
    public List<Bank> findByDescriptionIn(Collection<String> descriptions) {
        return this.jpa.findByDescriptionIn(descriptions);
    }

    @Override
    public Optional<Bank> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public Bank save(Bank entity) {
        return this.jpa.save(entity);
    }

    @Override
    public List<Bank> saveAll(Iterable<Bank> entities) {
        return this.jpa.saveAll(entities);
    }
}

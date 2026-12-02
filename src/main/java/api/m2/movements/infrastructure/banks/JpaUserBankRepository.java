package api.m2.movements.infrastructure.banks;

import api.m2.movements.domain.banks.UserBank;
import api.m2.movements.domain.banks.UserBankRepository;
import api.m2.movements.infrastructure.banks.datasource.jpa.UserBankJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JpaUserBankRepository implements UserBankRepository {

    private final UserBankJpaRepository jpa;

    @Override
    public void deleteByUserIdAndBankId(Long userId, Long bankId) {
        this.jpa.deleteByUserIdAndBankId(userId, bankId);
    }

    @Override
    public boolean existsByUserIdAndBankId(Long userId, Long bankId) {
        return this.jpa.existsByUserIdAndBankId(userId, bankId);
    }

    @Override
    public List<UserBank> findByUserId(Long userId) {
        return this.jpa.findByUserId(userId);
    }

    @Override
    public void linkBanksToUser(Long userId, Collection<Long> bankIds) {
        this.jpa.linkBanksToUser(userId, bankIds);
    }

    @Override
    public UserBank save(UserBank entity) {
        return this.jpa.save(entity);
    }
}

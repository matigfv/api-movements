package api.m2.movements.domain.banks;

import java.util.Collection;
import java.util.List;

public interface UserBankRepository {

    void deleteByUserIdAndBankId(Long userId, Long bankId);

    boolean existsByUserIdAndBankId(Long userId, Long bankId);

    List<UserBank> findByUserId(Long userId);

    void linkBanksToUser(Long userId, Collection<Long> bankIds);

    UserBank save(UserBank entity);
}

package api.m2.movements.application.banks;

import api.m2.movements.domain.banks.UserBank;
import api.m2.movements.dto.banks.BankRecord;
import api.m2.movements.infrastructure.banks.UserBankRepository;
import api.m2.movements.application.identity.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankQueryService {

    private final UserBankRepository userBankRepository;
    private final UserService userService;
    private final BankMapper bankMapper;

    @Transactional(readOnly = true)
    public List<BankRecord> getAllBanks() {
        var userId = userService.getMe().id();
        return userBankRepository.findByUserId(userId)
                .stream()
                .map(UserBank::getBank)
                .distinct()
                .map(bankMapper::toRecord)
                .toList();
    }
}

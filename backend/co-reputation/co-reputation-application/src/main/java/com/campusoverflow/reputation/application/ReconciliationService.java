package com.campusoverflow.reputation.application;

import com.campusoverflow.reputation.api.MismatchView;
import com.campusoverflow.reputation.domain.LedgerRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconciliationService {

    public record Mismatch(long userId, BigInteger accountReputation, BigInteger ledgerSum) {
    }

    private final ReputationAccountRepository accounts;
    private final LedgerRepository ledger;

    public ReconciliationService(ReputationAccountRepository accounts, LedgerRepository ledger) {
        this.accounts = accounts;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true)
    public List<Mismatch> reconcile() {
        List<ReputationAccount> allAccounts = accounts.findAll();
        Map<Long, Long> userSumMap = ledger.sumByUser();

        List<Mismatch> mismatchList = new ArrayList<>();
        for (ReputationAccount acc : allAccounts) {
            Long uid = acc.getUserId();
            BigInteger ledgerSum = BigInteger.valueOf(userSumMap.getOrDefault(uid, 0L));
            BigInteger rep = acc.getReputation();
            if (!rep.equals(ledgerSum)) {
                mismatchList.add(new Mismatch(uid, rep, ledgerSum));
            }
        }
        return mismatchList;
    }

    // 转成对外API的DTO
    public List<MismatchView> reconcileForApi() {
        return reconcile().stream()
                .map(m -> new MismatchView(m.userId(), m.accountReputation(), m.ledgerSum()))
                .toList();
    }
}

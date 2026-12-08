package com.campusoverflow.reputation.application;

import com.campusoverflow.reputation.api.MismatchView;
import com.campusoverflow.reputation.api.ReputationApi;
import com.campusoverflow.reputation.api.ReputationSummary;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReputationApiImpl implements ReputationApi {

    private final ReputationAccountRepository accounts;
    private final ReconciliationService reconciliationService;

    public ReputationApiImpl(ReputationAccountRepository accounts, ReconciliationService reconciliationService) {
        this.accounts = accounts;
        this.reconciliationService = reconciliationService;
    }

    @Override
    public ReputationSummary summary(long userId) {
        int reputation = accounts.findByUserId(userId)
                .map(account -> account.reputation().intValue())
                .orElse(0);
        return new ReputationSummary(userId, reputation);
    }

    /** 批量查询，避免列表页 N+1：未开户的用户按 0 返回。 */
    @Override
    public Map<Long, Integer> reputations(Collection<Long> userIds) {
        Map<Long, Integer> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        for (Long userId : userIds) {
            result.put(userId, 0);
        }
        for (ReputationAccount account : accounts.findAllByUserId(userIds)) {
            result.put(account.userId(), account.reputation().intValue());
        }
        return result;
    }

    @Override
    public List<MismatchView> reconcileAll() {
        return reconciliationService.reconcileForApi();
    }
}

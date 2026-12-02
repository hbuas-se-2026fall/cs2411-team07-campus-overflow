package com.campusoverflow.reputation.application;

import com.campusoverflow.reputation.api.MismatchView;
import com.campusoverflow.reputation.api.ReputationApi;
import com.campusoverflow.reputation.api.ReputationSummary;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import java.util.Collection;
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
        throw new UnsupportedOperationException("TODO(S3)：ReputationApiImpl.summary 尚未实现");
    }

    @Override
    public Map<Long, Integer> reputations(Collection<Long> userIds) {
        throw new UnsupportedOperationException("TODO(S3)：ReputationApiImpl.reputations 尚未实现");
    }

    @Override
    public List<MismatchView> reconcileAll() {
        return reconciliationService.reconcileForApi();
    }
}

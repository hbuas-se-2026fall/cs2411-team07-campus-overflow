package com.campusoverflow.reputation.application;

import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.infrastructure.persistence.ReputationAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.Optional;

@Service
public class ReputationAccountService {

    private final ReputationAccountRepository reputationAccountRepository;

    public ReputationAccountService(ReputationAccountRepository reputationAccountRepository) {
        this.reputationAccountRepository = reputationAccountRepository;
    }

    public Optional<ReputationAccount> getByUserId(Long userId) {
        return reputationAccountRepository.findByUserId(userId);
    }

    /**
     * 冻结可用积分
     */
    @Transactional
    public void freezePoint(Long userId, int val) {
        ReputationAccount account = getByUserId(userId)
                .orElseThrow(() -> new RuntimeException("声誉账号不存在"));
        account.freezePoints(val);
        reputationAccountRepository.save(account);
    }

    /**
     * 消耗冻结积分
     */
    @Transactional
    public void deductFrozenPoint(Long userId, int val) {
        ReputationAccount account = getByUserId(userId)
                .orElseThrow(() -> new RuntimeException("声誉账号不存在"));
        account.spendFrozen(val);
        reputationAccountRepository.save(account);
    }

    /**
     * 冻结积分退回可用
     */
    @Transactional
    public void unfreezePoint(Long userId, int val) {
        ReputationAccount account = getByUserId(userId)
                .orElseThrow(() -> new RuntimeException("声誉账号不存在"));
        account.refundFrozen(val);
        reputationAccountRepository.save(account);
    }

    /**
     * 修改声誉值
     */
    @Transactional
    public void addPoint(Long userId, BigInteger delta) {
        ReputationAccount account = getByUserId(userId)
                .orElseThrow(() -> new RuntimeException("声誉账号不存在"));
        account.applyReputation(delta);
        reputationAccountRepository.save(account);
    }
}

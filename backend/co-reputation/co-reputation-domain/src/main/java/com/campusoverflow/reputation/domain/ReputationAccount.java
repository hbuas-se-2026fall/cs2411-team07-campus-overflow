package com.campusoverflow.reputation.domain;

import com.campusoverflow.shared.domain.BusinessRuleException;
import java.math.BigInteger;
import java.util.Objects;

public class ReputationAccount {
    private final Long userId;
    private BigInteger reputation;
    private int availablePoints;
    private int frozenPoints;

    private ReputationAccount(Long userId, BigInteger initialReputation, int availablePoints, int frozenPoints) {
        this.userId = userId;
        this.reputation = initialReputation;
        this.availablePoints = availablePoints;
        this.frozenPoints = frozenPoints;
    }

    public static ReputationAccount create(Long userId, BigInteger initialReputation) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(initialReputation, "initialReputation must not be null");
        return new ReputationAccount(userId, initialReputation, 0, 0);
    }

    public static ReputationAccount reconstitute(Long userId, BigInteger rep, int availablePoints, int frozenPoints) {
        return new ReputationAccount(userId, rep, availablePoints, frozenPoints);
    }

    public ReputationAccount applyReputation(BigInteger delta) {
        this.reputation = this.reputation.add(delta);
        return this;
    }

    /** 开户：声誉 0，可用积分 = initialPoints（教师 1000 / 学生 0），冻结 0。 */
    public static ReputationAccount open(Long userId, int initialPoints) {
        Objects.requireNonNull(userId, "userId must not be null");
        if (initialPoints < 0) {
            throw new BusinessRuleException("REP-1006", "初始积分不能为负");
        }
        return new ReputationAccount(userId, BigInteger.ZERO, initialPoints, 0);
    }

    public void freezePoints(int val) {
        if (val < 0) {
            throw new BusinessRuleException("POINT_FROZEN_INVALID", "冻结数量不能为负");
        }
        if (availablePoints < val) {
            throw new BusinessRuleException("POINT_FROZEN_NOT_ENOUGH", "可用积分不足，无法冻结");
        }
        availablePoints -= val;
        frozenPoints += val;
    }

    public void spendFrozen(int val) {
        if (val < 0) {
            throw new BusinessRuleException("POINT_SPEND_INVALID", "消耗数量不能为负");
        }
        if (frozenPoints < val) {
            throw new BusinessRuleException("POINT_SPEND_NOT_ENOUGH", "冻结积分不足，无法消耗");
        }
        frozenPoints -= val;
    }

    public void refundFrozen(int val) {
        if (val < 0) {
            throw new BusinessRuleException("POINT_REFUND_INVALID", "退回数量不能为负");
        }
        if (frozenPoints < val) {
            throw new BusinessRuleException("POINT_REFUND_NOT_ENOUGH", "冻结积分不足，无法退回");
        }
        frozenPoints -= val;
        availablePoints += val;
    }

    public Long userId() {
        return userId;
    }

    public BigInteger reputation() {
        return reputation;
    }

    public int availablePoints() {
        return availablePoints;
    }

    public int frozenPoints() {
        return frozenPoints;
    }

    public Long getUserId() {
        return userId;
    }

    public BigInteger getReputation() {
        return reputation;
    }
}

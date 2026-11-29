package com.campusoverflow.reputation.domain;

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

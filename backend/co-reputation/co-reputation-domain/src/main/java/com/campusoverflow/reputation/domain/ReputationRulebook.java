package com.campusoverflow.reputation.domain;

import java.math.BigInteger;

public class ReputationRulebook {

    // 投票增量：newEffect - oldEffect
    public static int voteDelta(int oldValue, int newValue) {
        return effect(newValue) - effect(oldValue);
    }

    private static int effect(int vote) {
        return switch (vote) {
            case 1 -> 10;
            case -1 -> -2;
            default -> 0;
        };
    }

    public static long acceptedDelta(long authorId, long questionOwnerId) {
        if (authorId == questionOwnerId) {
            return 0;
        }
        return 15;
    }

    public static BigInteger applyDailyCap(BigInteger incoming, BigInteger alreadyGained) {
        // 负数扣分直接放行，不做上限控制
        if (incoming.compareTo(BigInteger.ZERO) < 0) {
            return incoming;
        }
        BigInteger cap = BigInteger.valueOf(200);
        BigInteger remain = cap.subtract(alreadyGained);
        if (remain.compareTo(BigInteger.ZERO) <= 0) {
            return BigInteger.ZERO;
        }
        return incoming.min(remain);
    }

    public static int initialPoints(boolean isTeacher) {
        return isTeacher ? 1000 : 0;
    }
}

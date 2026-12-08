package com.campusoverflow.reputation.domain;

import java.util.EnumSet;
import java.util.Set;

/** 徽章授予规则（纯函数，易于测试与扩展）。里程碑是累积的：达标即授予对应徽章。 */
public final class BadgePolicy {

    public static final long FIRST_ACCEPTED_AT = 1;
    public static final long HELPER_10_AT = 10;
    public static final int REPUTATION_100_AT = 100;
    public static final int REPUTATION_1000_AT = 1000;

    private BadgePolicy() {
    }

    public static Set<BadgeType> forAcceptedCount(long acceptedCount) {
        Set<BadgeType> badges = EnumSet.noneOf(BadgeType.class);
        if (acceptedCount >= FIRST_ACCEPTED_AT) {
            badges.add(BadgeType.FIRST_ACCEPTED);
        }
        if (acceptedCount >= HELPER_10_AT) {
            badges.add(BadgeType.HELPER_10);
        }
        return badges;
    }

    public static Set<BadgeType> forReputation(int reputation) {
        Set<BadgeType> badges = EnumSet.noneOf(BadgeType.class);
        if (reputation >= REPUTATION_100_AT) {
            badges.add(BadgeType.REPUTATION_100);
        }
        if (reputation >= REPUTATION_1000_AT) {
            badges.add(BadgeType.REPUTATION_1000);
        }
        return badges;
    }
}

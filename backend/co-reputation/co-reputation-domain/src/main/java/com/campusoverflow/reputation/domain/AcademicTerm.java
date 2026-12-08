package com.campusoverflow.reputation.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;

/**
 * 排行榜周期键。学期划分（可按学校校历调整）：2–7 月为春季学期，8–12 月与次年 1 月为秋季学期。
 */
public final class AcademicTerm {

    public static final ZoneId CAMPUS_ZONE = ZoneId.of("Asia/Shanghai");

    private AcademicTerm() {
    }

    /** 学期键：2–7 月 YYYY-SPRING；8–12 月 YYYY-FALL；1 月属上一年 (YYYY−1)-FALL。 */
    public static String termKey(Instant at) {
        LocalDate date = campusDate(at);
        int year = date.getYear();
        int month = date.getMonthValue();
        if (month == 1) {
            return (year - 1) + "-FALL";
        }
        return month <= 7 ? year + "-SPRING" : year + "-FALL";
    }

    /** 周键：ISO 周年 + 两位周序号，如 2026-W41。 */
    public static String weekKey(Instant at) {
        LocalDate date = campusDate(at);
        int weekYear = date.get(IsoFields.WEEK_BASED_YEAR);
        int week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        return String.format("%d-W%02d", weekYear, week);
    }

    /** 月键：YYYY-MM，如 2026-10。 */
    public static String monthKey(Instant at) {
        LocalDate date = campusDate(at);
        return String.format("%d-%02d", date.getYear(), date.getMonthValue());
    }

    /** 统一按校园时区（Asia/Shanghai）计算日历，避免 UTC 跨日/跨周偏移。 */
    private static LocalDate campusDate(Instant at) {
        return at.atZone(CAMPUS_ZONE).toLocalDate();
    }
}

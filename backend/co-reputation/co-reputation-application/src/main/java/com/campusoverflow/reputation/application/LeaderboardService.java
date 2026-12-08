package com.campusoverflow.reputation.application;

import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.reputation.api.event.ReputationChangedEvent;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import com.campusoverflow.shared.event.ProcessedEventStore;
import com.campusoverflow.shared.page.PageRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 排行榜：周/月/学期榜来自 Redis ZSET，总榜直接读账户表。 */
@Service
public class LeaderboardService {

    /** 消费端幂等标识：同一 ReputationChanged 事件重复投递时只更新一次分数。 */
    static final String CONSUMER = "reputation.leaderboard";

    private final LeaderboardStore store;
    private final ReputationAccountRepository accounts;
    private final IdentityApi identity;
    private final ProcessedEventStore processed;
    private final Clock clock;

    public LeaderboardService(LeaderboardStore store, ReputationAccountRepository accounts, IdentityApi identity,
                              ProcessedEventStore processed, Clock clock) {
        this.store = store;
        this.accounts = accounts;
        this.identity = identity;
        this.processed = processed;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void on(ReputationChangedEvent e) {
        if (processed.markProcessed(e.eventId(), CONSUMER)) {
            store.increment(e.userId(), e.delta(), e.occurredAt());
        }
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryView> top(LeaderboardPeriod period, int limit) {
        int size = Math.min(Math.max(limit, 1), PageRequest.MAX_SIZE);
        List<LeaderboardStore.Entry> entries = period == LeaderboardPeriod.ALL
                ? accounts.topByReputation(size).stream()
                        .map(a -> new LeaderboardStore.Entry(a.userId(), a.reputation().longValue()))
                        .toList()
                : store.top(period, clock.instant(), size);
        if (entries.isEmpty()) {
            return List.of();
        }
        Map<Long, UserSummary> users = identity.findUsers(entries.stream()
                .map(LeaderboardStore.Entry::userId)
                .toList());
        List<LeaderboardEntryView> rows = new ArrayList<>(entries.size());
        int rank = 1;
        for (LeaderboardStore.Entry entry : entries) {
            UserSummary user = users.get(entry.userId());
            rows.add(new LeaderboardEntryView(rank++, entry.userId(),
                    user == null ? "用户" + entry.userId() : user.displayName(),
                    user != null && user.verified(), entry.score()));
        }
        return rows;
    }
}

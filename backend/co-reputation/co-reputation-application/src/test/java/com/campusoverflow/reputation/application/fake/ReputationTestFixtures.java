package com.campusoverflow.reputation.application.fake;

import com.campusoverflow.identity.api.CourseSummary;
import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.qa.api.QaQueryApi;
import com.campusoverflow.qa.api.QuestionRef;
import com.campusoverflow.reputation.application.LeaderboardPeriod;
import com.campusoverflow.reputation.application.LeaderboardStore;
import com.campusoverflow.reputation.domain.BadgeAward;
import com.campusoverflow.reputation.domain.BadgeRepository;
import com.campusoverflow.reputation.domain.BadgeType;
import com.campusoverflow.reputation.domain.Bounty;
import com.campusoverflow.reputation.domain.BountyRepository;
import com.campusoverflow.reputation.domain.BountyStatus;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.LedgerRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.audit.AuditTrail;
import com.campusoverflow.shared.event.IntegrationEvent;
import com.campusoverflow.shared.event.IntegrationEventPublisher;
import com.campusoverflow.shared.event.ProcessedEventStore;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reputation 应用层单元测试夹具（PB-30 / T2-11）：
 * 内存仓储 + RecordingEvents + StubIdentity + StubQa + 可推进的固定时钟。
 * 全部为纯内存实现，测试不依赖 Spring、MySQL、Redis。
 */
public final class ReputationTestFixtures {

    public static final Instant NOW = Instant.parse("2026-10-08T02:00:00Z");

    private ReputationTestFixtures() {
    }

    /** 可推进的时钟：到期退款等时间相关用例不 sleep，直接 advance。 */
    public static final class MutableClock extends Clock {

        private Instant current;
        private final ZoneId zone;

        public MutableClock(Instant start) {
            this(start, ZoneOffset.UTC);
        }

        public MutableClock(Instant start, ZoneId zone) {
            this.current = start;
            this.zone = zone;
        }

        public void advance(Duration duration) {
            this.current = current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId newZone) {
            return new MutableClock(current, newZone);
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    public static final class InMemoryAccounts implements ReputationAccountRepository {

        private final Map<Long, ReputationAccount> store = new LinkedHashMap<>();

        /** 测试准备：直接放入账户（等价于已开户）。 */
        public InMemoryAccounts with(ReputationAccount account) {
            store.put(account.userId(), account);
            return this;
        }

        public ReputationAccount get(long userId) {
            return store.get(userId);
        }

        @Override
        public Optional<ReputationAccount> findByUserId(long userId) {
            return Optional.ofNullable(store.get(userId));
        }

        @Override
        public List<ReputationAccount> findAllByUserId(Collection<Long> userIds) {
            return userIds.stream().map(store::get).filter(Objects::nonNull).toList();
        }

        @Override
        public List<ReputationAccount> topByReputation(int limit) {
            return store.values().stream()
                    .sorted(Comparator.comparingLong((ReputationAccount a) -> a.reputation().longValue()).reversed()
                            .thenComparingLong(ReputationAccount::userId))
                    .limit(limit)
                    .toList();
        }

        @Override
        public List<ReputationAccount> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public ReputationAccount save(ReputationAccount account) {
            store.put(account.userId(), account);
            return account;
        }
    }

    public static final class InMemoryLedger implements LedgerRepository {

        private final List<LedgerEntry> entries = new ArrayList<>();
        private long nextId = 1;

        @Override
        public boolean exists(String eventId, long userId, ReputationReason reason) {
            return entries.stream().anyMatch(e -> e.eventId().equals(eventId) && e.userId() == userId
                    && e.reason() == reason);
        }

        @Override
        public void append(LedgerEntry entry) {
            entries.add(new LedgerEntry(nextId++, entry.userId(), entry.eventId(), entry.reason(), entry.delta(),
                    entry.refType(), entry.refId(), entry.createdAt()));
        }

        @Override
        public PageResult<LedgerEntry> findByUser(long userId, PageRequest page) {
            List<LedgerEntry> rows = entries.stream()
                    .filter(e -> e.userId() == userId)
                    .sorted(Comparator.comparingLong(LedgerEntry::id).reversed())
                    .toList();
            int from = Math.min(page.offset(), rows.size());
            int to = Math.min(from + page.size(), rows.size());
            return new PageResult<>(rows.subList(from, to), rows.size(), page.page(), page.size());
        }

        @Override
        public long countByUserAndReason(long userId, ReputationReason reason) {
            return entries.stream().filter(e -> e.userId() == userId && e.reason() == reason).count();
        }

        @Override
        public int sumPositiveVoteDeltaSince(long userId, Instant since) {
            return entries.stream()
                    .filter(e -> e.userId() == userId && e.reason().isVote() && e.delta() > 0
                            && !e.createdAt().isBefore(since))
                    .mapToInt(LedgerEntry::delta)
                    .sum();
        }

        @Override
        public Map<Long, Long> sumByUser() {
            Map<Long, Long> sums = new HashMap<>();
            for (LedgerEntry e : entries) {
                sums.merge(e.userId(), (long) e.delta(), Long::sum);
            }
            return sums;
        }

        public List<LedgerEntry> all() {
            return List.copyOf(entries);
        }
    }

    public static final class InMemoryBounties implements BountyRepository {

        private final List<Bounty> store = new ArrayList<>();
        private long nextId = 1;

        @Override
        public Optional<Bounty> findOpenByQuestion(long questionId) {
            return store.stream()
                    .filter(b -> b.questionId() == questionId && b.status() == BountyStatus.OPEN)
                    .findFirst();
        }

        @Override
        public Optional<Bounty> findLatestByQuestion(long questionId) {
            return store.stream()
                    .filter(b -> b.questionId() == questionId)
                    .max(Comparator.comparingLong(Bounty::id));
        }

        @Override
        public List<Bounty> findDue(Instant now, int limit) {
            return store.stream()
                    .filter(b -> b.status() == BountyStatus.OPEN && !now.isBefore(b.expiresAt()))
                    .sorted(Comparator.comparing(Bounty::expiresAt))
                    .limit(limit)
                    .toList();
        }

        @Override
        public Bounty save(Bounty bounty) {
            if (bounty.id() == null) {
                bounty.assignId(nextId++);
                store.add(bounty);
            } else {
                store.replaceAll(b -> b.id().equals(bounty.id()) ? bounty : b);
            }
            return bounty;
        }

        public List<Bounty> all() {
            return List.copyOf(store);
        }
    }

    public static final class InMemoryBadges implements BadgeRepository {

        private final List<BadgeAward> awards = new ArrayList<>();

        @Override
        public boolean has(long userId, BadgeType type) {
            return awards.stream().anyMatch(a -> a.userId() == userId && a.type() == type);
        }

        @Override
        public void award(BadgeAward award) {
            awards.add(award);
        }

        @Override
        public List<BadgeAward> findByUser(long userId) {
            return awards.stream().filter(a -> a.userId() == userId).toList();
        }
    }

    public static final class RecordingEvents implements IntegrationEventPublisher {

        private final List<IntegrationEvent> published = new ArrayList<>();

        @Override
        public void publish(IntegrationEvent event) {
            published.add(event);
        }

        public List<IntegrationEvent> all() {
            return List.copyOf(published);
        }

        /** 按事件类型过滤，便于断言“发布了几条 BountyAwarded”。 */
        public <T extends IntegrationEvent> List<T> ofType(Class<T> type) {
            return published.stream().filter(type::isInstance).map(type::cast).toList();
        }
    }

    public static final class RecordingAudit implements AuditTrail {

        private final List<String> records = new ArrayList<>();

        @Override
        public void record(String action, Long actorId, String targetType, String targetId, String detail) {
            records.add(action + ":" + actorId + ":" + targetType + ":" + targetId + ":" + detail);
        }

        public List<String> all() {
            return List.copyOf(records);
        }
    }

    public static final class StubIdentity implements IdentityApi {

        private final Map<Long, UserSummary> users = new LinkedHashMap<>();
        private final Set<Long> courseManagers = new HashSet<>();

        public StubIdentity withUser(long id, String displayName, Role role, boolean verified) {
            users.put(id, new UserSummary(id, displayName, role, verified, "计算机学院"));
            return this;
        }

        public StubIdentity withCourseManager(long userId) {
            courseManagers.add(userId);
            return this;
        }

        @Override
        public Optional<UserSummary> findUser(long userId) {
            return Optional.ofNullable(users.get(userId));
        }

        @Override
        public Map<Long, UserSummary> findUsers(Collection<Long> userIds) {
            return userIds.stream().filter(users::containsKey).collect(Collectors.toMap(id -> id, users::get));
        }

        @Override
        public Optional<UserSummary> findByDisplayName(String displayName) {
            return users.values().stream().filter(u -> u.displayName().equals(displayName)).findFirst();
        }

        @Override
        public Optional<CourseSummary> findCourse(long courseId) {
            return Optional.empty();
        }

        @Override
        public boolean canManageCourse(long userId, Long courseId) {
            return courseManagers.contains(userId);
        }
    }

    public static final class StubQa implements QaQueryApi {

        private final Map<Long, QuestionRef> questions = new LinkedHashMap<>();

        public StubQa withQuestion(QuestionRef question) {
            questions.put(question.id(), question);
            return this;
        }

        @Override
        public Optional<QuestionRef> findQuestion(long questionId) {
            return Optional.ofNullable(questions.get(questionId));
        }
    }

    /** 内存版排行榜：周/月/学期共用一份分数累加，便于断言幂等。 */
    public static final class InMemoryLeaderboard implements LeaderboardStore {

        private final Map<Long, Long> scores = new LinkedHashMap<>();
        private final List<String> increments = new ArrayList<>();

        @Override
        public void increment(long userId, int delta, Instant at) {
            scores.merge(userId, (long) delta, Long::sum);
            increments.add(userId + "@" + at + ":" + delta);
        }

        @Override
        public List<Entry> top(LeaderboardPeriod period, Instant at, int limit) {
            return scores.entrySet().stream()
                    .sorted(Map.Entry.<Long, Long>comparingByValue().reversed()
                            .thenComparing(Map.Entry.comparingByKey()))
                    .limit(limit)
                    .map(e -> new Entry(e.getKey(), e.getValue()))
                    .toList();
        }

        public Map<Long, Long> scores() {
            return Map.copyOf(scores);
        }

        public int incrementCount() {
            return increments.size();
        }
    }

    /** 消费端幂等守卫：第一次 markProcessed 返回 true，之后返回 false。 */
    public static final class InMemoryProcessed implements ProcessedEventStore {

        private final Set<String> keys = new LinkedHashSet<>();

        @Override
        public boolean markProcessed(String eventId, String consumer) {
            return keys.add(consumer + ":" + eventId);
        }
    }
}

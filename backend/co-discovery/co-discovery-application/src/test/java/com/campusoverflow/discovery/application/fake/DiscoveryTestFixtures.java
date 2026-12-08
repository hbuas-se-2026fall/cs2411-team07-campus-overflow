package com.campusoverflow.discovery.application.fake;

import com.campusoverflow.discovery.domain.notification.Notification;
import com.campusoverflow.discovery.domain.notification.NotificationRepository;
import com.campusoverflow.discovery.domain.search.SearchDocument;
import com.campusoverflow.discovery.domain.search.SearchHit;
import com.campusoverflow.discovery.domain.search.SearchIndex;
import com.campusoverflow.discovery.domain.search.SearchPort;
import com.campusoverflow.discovery.domain.search.SearchQuery;
import com.campusoverflow.identity.api.CourseSummary;
import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.shared.event.ProcessedEventStore;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Role;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Discovery 应用层单元测试夹具（PB-39 / T3-08）：全部纯内存实现，
 * 不依赖 Spring、MySQL、Redis，便于直接断言“同一事件投递两次只生效一次”。
 */
public final class DiscoveryTestFixtures {

    public static final Instant NOW = Instant.parse("2026-10-22T02:00:00Z");

    private DiscoveryTestFixtures() {
    }

    /** 消费端幂等守卫：第一次 markProcessed 返回 true，之后返回 false。 */
    public static final class InMemoryProcessed implements ProcessedEventStore {

        private final Set<String> keys = new LinkedHashSet<>();

        @Override
        public boolean markProcessed(String eventId, String consumer) {
            return keys.add(consumer + ":" + eventId);
        }

        public int size() {
            return keys.size();
        }
    }

    public static final class StubIdentity implements IdentityApi {

        private final Map<Long, UserSummary> users = new LinkedHashMap<>();
        private int findUsersCalls;

        public StubIdentity withUser(long id, String displayName, Role role, boolean verified) {
            users.put(id, new UserSummary(id, displayName, role, verified, "计算机学院"));
            return this;
        }

        @Override
        public Optional<UserSummary> findUser(long userId) {
            return Optional.ofNullable(users.get(userId));
        }

        @Override
        public Map<Long, UserSummary> findUsers(Collection<Long> userIds) {
            findUsersCalls++;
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
            return false;
        }

        /** 断言“批量取作者”只发生一次，守住 N+1 约束。 */
        public int findUsersCalls() {
            return findUsersCalls;
        }
    }

    /** 内存投影：记录调用次数以便断言幂等，同时保留可查询的文档集。 */
    public static final class InMemorySearchIndex implements SearchIndex {

        private final Map<Long, SearchDocument> documents = new LinkedHashMap<>();
        private final Map<Long, Integer> scores = new LinkedHashMap<>();
        private final Map<Long, Integer> answerCounts = new LinkedHashMap<>();
        private final Set<Long> accepted = new LinkedHashSet<>();
        private final Set<Long> bountyOpen = new LinkedHashSet<>();
        private final Set<Long> deleted = new LinkedHashSet<>();
        private final List<String> operations = new ArrayList<>();

        @Override
        public void insert(SearchDocument document) {
            operations.add("insert:" + document.questionId());
            documents.put(document.questionId(), document);
            answerCounts.putIfAbsent(document.questionId(), 0);
            scores.putIfAbsent(document.questionId(), 0);
        }

        @Override
        public void updateText(long questionId, String title, String bodyText, List<String> tags, Instant at) {
            operations.add("updateText:" + questionId);
            SearchDocument current = documents.get(questionId);
            if (current == null) {
                return;
            }
            documents.put(questionId, new SearchDocument(questionId, current.courseId(), current.authorId(), title,
                    bodyText, tags, current.createdAt()));
        }

        @Override
        public void adjustAnswerCount(long questionId, int delta, Instant at) {
            operations.add("answerCount:" + questionId + ":" + delta);
            answerCounts.merge(questionId, delta, Integer::sum);
        }

        @Override
        public void adjustScore(long questionId, int delta) {
            operations.add("score:" + questionId + ":" + delta);
            scores.merge(questionId, delta, Integer::sum);
        }

        @Override
        public void markAccepted(long questionId, Instant at) {
            operations.add("accepted:" + questionId);
            accepted.add(questionId);
        }

        @Override
        public void setBountyOpen(long questionId, boolean open) {
            operations.add("bounty:" + questionId + ":" + open);
            if (open) {
                bountyOpen.add(questionId);
            } else {
                bountyOpen.remove(questionId);
            }
        }

        @Override
        public void markDeleted(long questionId) {
            operations.add("deleted:" + questionId);
            deleted.add(questionId);
        }

        @Override
        public List<String> findTags(long questionId) {
            SearchDocument doc = documents.get(questionId);
            return doc == null ? List.of() : doc.tags();
        }

        @Override
        public List<RelatedCandidate> findCandidatesSharingTags(long questionId, List<String> tags, int limit) {
            Set<String> mine = Set.copyOf(tags);
            return documents.values().stream()
                    .filter(doc -> doc.questionId() != questionId)
                    .filter(doc -> !deleted.contains(doc.questionId()))
                    .map(doc -> {
                        int shared = (int) doc.tags().stream().filter(mine::contains).count();
                        return new RelatedCandidate(doc.questionId(), doc.title(), shared, doc.tags().size(),
                                scores.getOrDefault(doc.questionId(), 0),
                                answerCounts.getOrDefault(doc.questionId(), 0),
                                accepted.contains(doc.questionId()));
                    })
                    .filter(candidate -> candidate.sharedTags() > 0)
                    .limit(limit)
                    .toList();
        }

        /** 测试准备：直接放入一篇已索引的文档。 */
        public InMemorySearchIndex withDocument(SearchDocument document) {
            insert(document);
            return this;
        }

        public InMemorySearchIndex withScore(long questionId, int score) {
            scores.put(questionId, score);
            return this;
        }

        public int documentCount() {
            return documents.size();
        }

        public SearchDocument document(long questionId) {
            return documents.get(questionId);
        }

        public int answerCount(long questionId) {
            return answerCounts.getOrDefault(questionId, 0);
        }

        public int score(long questionId) {
            return scores.getOrDefault(questionId, 0);
        }

        public boolean isAccepted(long questionId) {
            return accepted.contains(questionId);
        }

        public boolean isDeleted(long questionId) {
            return deleted.contains(questionId);
        }

        public boolean isBountyOpen(long questionId) {
            return bountyOpen.contains(questionId);
        }

        public List<String> operations() {
            return List.copyOf(operations);
        }
    }

    /** 搜索端口桩：返回预置命中，并记录最后一次查询条件。 */
    public static final class StubSearchPort implements SearchPort {

        private final List<SearchHit> hits = new ArrayList<>();
        private SearchQuery lastQuery;

        public StubSearchPort withHit(SearchHit hit) {
            hits.add(hit);
            return this;
        }

        @Override
        public PageResult<SearchHit> search(SearchQuery query) {
            this.lastQuery = query;
            int from = Math.min(query.page().offset(), hits.size());
            int to = Math.min(from + query.page().size(), hits.size());
            return new PageResult<>(hits.subList(from, to), hits.size(), query.page().page(), query.page().size());
        }

        public SearchQuery lastQuery() {
            return lastQuery;
        }
    }

    /** 内存通知仓储：供通知相关用例（T3-06/T3-07）复用。 */
    public static final class InMemoryNotifications implements NotificationRepository {

        private final List<Notification> store = new ArrayList<>();
        private long nextId = 1;

        @Override
        public boolean exists(String sourceEventId, long recipientId) {
            return store.stream()
                    .anyMatch(n -> n.sourceEventId().equals(sourceEventId) && n.recipientId() == recipientId);
        }

        /** 与 {@link #exists(String, long)} 等价，保留两个方法名以兼容领域接口的两套命名。 */
        @Override
        public boolean existsBySourceEventIdAndRecipientId(String sourceEventId, long recipientId) {
            return exists(sourceEventId, recipientId);
        }

        @Override
        public Notification save(Notification notification) {
            if (notification.id() == null) {
                notification.assignId(nextId++);
                store.add(notification);
            }
            return notification;
        }

        @Override
        public Optional<Notification> findById(long id) {
            return store.stream().filter(n -> n.id() != null && n.id() == id).findFirst();
        }

        @Override
        public PageResult<Notification> findByRecipient(long recipientId, PageRequest page) {
            List<Notification> rows = store.stream()
                    .filter(n -> n.recipientId() == recipientId)
                    .sorted(Comparator.comparing(Notification::createdAt).reversed())
                    .toList();
            int from = Math.min(page.offset(), rows.size());
            int to = Math.min(from + page.size(), rows.size());
            return new PageResult<>(rows.subList(from, to), rows.size(), page.page(), page.size());
        }

        @Override
        public long countUnread(long recipientId) {
            return store.stream().filter(n -> n.recipientId() == recipientId && !n.read()).count();
        }

        @Override
        public int markAllRead(long recipientId) {
            int changed = 0;
            for (Notification n : store) {
                if (n.recipientId() == recipientId && !n.read()) {
                    n.markRead(recipientId);
                    changed++;
                }
            }
            return changed;
        }

        public List<Notification> all() {
            return List.copyOf(store);
        }

        public long countByRecipient(long recipientId) {
            return store.stream().filter(n -> n.recipientId() == recipientId).count();
        }
    }
}
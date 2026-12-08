package com.campusoverflow.discovery.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures;
import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures.InMemorySearchIndex;
import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures.StubIdentity;
import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures.StubSearchPort;
import com.campusoverflow.discovery.domain.search.SearchDocument;
import com.campusoverflow.discovery.domain.search.SearchHit;
import com.campusoverflow.discovery.domain.search.SearchQuery;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Role;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** T3-05 / PB-31、PB-33：搜索查询服务与相关问题推荐。 */
class DiscoveryQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-22T02:00:00Z");

    private StubSearchPort searchPort;
    private InMemorySearchIndex index;
    private StubIdentity identity;
    private DiscoveryQueryService service;

    @BeforeEach
    void setUp() {
        searchPort = new StubSearchPort();
        index = new InMemorySearchIndex();
        identity = new StubIdentity()
                .withUser(7L, "王小明", Role.STUDENT, true)
                .withUser(9L, "李老师", Role.TEACHER, true);
        service = new DiscoveryQueryService(searchPort, index, identity);
    }

    private SearchHit hit(long questionId, long authorId) {
        return new SearchHit(questionId, "红黑树插入为什么失衡？", "...插入后旋转逻辑看不懂...",
                List.of("java", "数据结构"), 1L, authorId, 3, 2, true, false, NOW);
    }

    @Test
    @DisplayName("搜索结果批量补全作者信息，不产生 N+1 查询")
    void searchResolvesAuthorsInSingleBatch() {
        searchPort.withHit(hit(100L, 7L)).withHit(hit(101L, 9L)).withHit(hit(102L, 7L));
        SearchQuery query = new SearchQuery("红黑树", null, null, null, false, false, new PageRequest(1, 20));

        PageResult<SearchResultView> result = service.search(query);

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.items()).extracting(SearchResultView::id).containsExactly(100L, 101L, 102L);
        assertThat(result.items().get(1).author().displayName()).isEqualTo("李老师");
        assertThat(result.items().get(1).author().role()).isEqualTo(Role.TEACHER.name());
        assertThat(result.items().get(0).author().displayName()).isEqualTo("王小明");
        assertThat(result.items().get(0).tags()).containsExactly("java", "数据结构");
        assertThat(searchPort.lastQuery()).isSameAs(query);
        assertThat(identity.findUsersCalls()).isEqualTo(1);
    }

    @Test
    @DisplayName("作者已注销或不可见时，用占位作者兜底而不是抛异常")
    void searchFallsBackWhenAuthorCannotBeResolved() {
        searchPort.withHit(hit(200L, 404L));

        PageResult<SearchResultView> result = service.search(
                new SearchQuery("红黑树", null, null, null, false, false, new PageRequest(1, 20)));

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).author().id()).isEqualTo(404L);
        assertThat(result.items().get(0).author().displayName()).isEqualTo("某同学");
        assertThat(result.items().get(0).author().verified()).isFalse();
    }

    @Test
    @DisplayName("没有关键词的空结果集不会去查身份上下文")
    void emptySearchDoesNotHitIdentity() {
        PageResult<SearchResultView> result = service.search(
                new SearchQuery(null, null, null, null, false, false, new PageRequest(1, 20)));

        assertThat(result.items()).isEmpty();
        assertThat(result.total()).isZero();
        assertThat(identity.findUsersCalls()).isZero();
    }

    @Test
    @DisplayName("问题没有标签时没有相关问题")
    void relatedIsEmptyWhenQuestionHasNoTags() {
        index.withDocument(new SearchDocument(100L, 1L, 7L, "无标签问题", "正文", List.of(), NOW));

        assertThat(service.related(100L, 5)).isEmpty();
        assertThat(service.related(999L, 5)).isEmpty();
    }

    @Test
    @DisplayName("相关问题按 Jaccard 相似度降序，并截取 limit 条")
    void relatedRanksByJaccardAndAppliesLimit() {
        index.withDocument(new SearchDocument(100L, 1L, 7L, "红黑树插入为什么失衡？", "正文",
                List.of("java", "数据结构", "算法"), NOW));
        index.withDocument(new SearchDocument(201L, 1L, 7L, "HashMap 扩容机制", "正文",
                List.of("java", "数据结构"), NOW));
        index.withDocument(new SearchDocument(202L, 1L, 7L, "Java 线程池参数", "正文",
                List.of("java"), NOW));
        index.withDocument(new SearchDocument(203L, 1L, 9L, "红黑树删除场景", "正文",
                List.of("java", "数据结构", "算法", "集合"), NOW));

        List<RelatedQuestionView> related = service.related(100L, 2);

        assertThat(related).extracting(RelatedQuestionView::id).containsExactly(203L, 201L);
        // 203：3/(4+3-3)=0.75；201：2/(2+3-2)=2/3
        assertThat(related.get(0).similarity()).isEqualTo(0.75);
        assertThat(related.get(1).similarity()).isCloseTo(2.0 / 3.0, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    @DisplayName("limit 非正数时直接返回空列表，不访问索引")
    void relatedWithNonPositiveLimitReturnsEmpty() {
        assertThat(service.related(100L, 0)).isEmpty();
        assertThat(index.operations()).isEmpty();
    }
}
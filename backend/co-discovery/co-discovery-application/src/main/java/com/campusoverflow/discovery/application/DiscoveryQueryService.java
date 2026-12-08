package com.campusoverflow.discovery.application;

import com.campusoverflow.discovery.domain.search.RelatedQuestionPolicy;
import com.campusoverflow.discovery.domain.search.SearchHit;
import com.campusoverflow.discovery.domain.search.SearchIndex;
import com.campusoverflow.discovery.domain.search.SearchPort;
import com.campusoverflow.discovery.domain.search.SearchQuery;
import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Role;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 用例：搜索与筛选、相关问题推荐。 */
@Service
@Transactional(readOnly = true)
public class DiscoveryQueryService {

    /** 相关问题候选池上限：先在库内粗筛，再在内存里按 Jaccard 精排。 */
    private static final int CANDIDATE_POOL = 50;

    private static final String UNKNOWN_DISPLAY_NAME = "某同学";

    private final SearchPort search;
    private final SearchIndex index;
    private final IdentityApi identity;

    public DiscoveryQueryService(SearchPort search, SearchIndex index, IdentityApi identity) {
        this.search = search;
        this.index = index;
        this.identity = identity;
    }

    public PageResult<SearchResultView> search(SearchQuery query) {
        PageResult<SearchHit> hits = search.search(query);
        List<Long> authorIds = hits.items().stream().map(SearchHit::authorId).distinct().toList();
        // 批量取作者，避免逐条查询造成的 N+1。
        Map<Long, UserSummary> authors = authorIds.isEmpty() ? Map.of() : identity.findUsers(authorIds);
        return hits.map(hit -> toView(hit, authors.get(hit.authorId())));
    }

    public List<RelatedQuestionView> related(long questionId, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        List<String> tags = index.findTags(questionId);
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        int ownTagCount = tags.size();
        List<SearchIndex.RelatedCandidate> candidates =
                index.findCandidatesSharingTags(questionId, tags, CANDIDATE_POOL);
        List<SearchIndex.RelatedCandidate> ranked = RelatedQuestionPolicy.rank(candidates, ownTagCount, limit);
        return ranked.stream()
                .map(c -> new RelatedQuestionView(c.questionId(), c.title(), c.answerCount(), c.accepted(),
                        RelatedQuestionPolicy.jaccard(c.sharedTags(), c.tagCount(), ownTagCount)))
                .toList();
    }

    private static SearchResultView toView(SearchHit hit, UserSummary author) {
        SearchResultView.Author authorView = author == null
                ? new SearchResultView.Author(hit.authorId(), UNKNOWN_DISPLAY_NAME, Role.STUDENT.name(), false)
                : new SearchResultView.Author(author.id(), author.displayName(), author.role().name(),
                        author.verified());
        return new SearchResultView(hit.questionId(), hit.title(), hit.snippet(), hit.tags(), hit.courseId(),
                authorView, hit.score(), hit.answerCount(), hit.accepted(), hit.bountyOpen(), hit.createdAt());
    }
}
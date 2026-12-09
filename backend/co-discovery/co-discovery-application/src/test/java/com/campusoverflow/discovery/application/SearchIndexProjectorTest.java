package com.campusoverflow.discovery.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures;
import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures.InMemoryProcessed;
import com.campusoverflow.discovery.application.fake.DiscoveryTestFixtures.InMemorySearchIndex;
import com.campusoverflow.qa.api.event.AnswerAcceptedEvent;
import com.campusoverflow.qa.api.event.AnswerSubmittedEvent;
import com.campusoverflow.qa.api.event.ContentDeletedEvent;
import com.campusoverflow.qa.api.event.QuestionEditedEvent;
import com.campusoverflow.qa.api.event.QuestionPostedEvent;
import com.campusoverflow.qa.api.event.VoteCastEvent;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import com.campusoverflow.reputation.api.event.BountyClosedEvent;
import com.campusoverflow.reputation.api.event.BountyOpenedEvent;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** T3-04 / PB-32：搜索投影器的折叠规则与消费端幂等。 */
class SearchIndexProjectorTest {

    private static final long QUESTION_ID = 100L;
    private static final long AUTHOR_ID = 7L;

    private InMemorySearchIndex index;
    private InMemoryProcessed processed;
    private SearchIndexProjector projector;

    @BeforeEach
    void setUp() {
        index = new InMemorySearchIndex();
        processed = new InMemoryProcessed();
        projector = new SearchIndexProjector(index, processed);
    }

    private QuestionPostedEvent posted(String eventId) {
        return new QuestionPostedEvent(eventId, DiscoveryTestFixtures.NOW, QUESTION_ID, AUTHOR_ID, 1L,
                "红黑树插入为什么失衡？", "插入后旋转逻辑看不懂", List.of("java", "数据结构"));
    }

    @Test
    @DisplayName("问题发布事件被重复投递时，投影只写入一次")
    void questionPostedIsProjectedOnceEvenIfRedelivered() {
        QuestionPostedEvent event = posted("evt-posted-1");

        projector.on(event);
        projector.on(event);

        assertThat(index.documentCount()).isEqualTo(1);
        assertThat(index.operations()).containsExactly("insert:" + QUESTION_ID);
        assertThat(index.document(QUESTION_ID).authorId()).isEqualTo(AUTHOR_ID);
        assertThat(index.document(QUESTION_ID).tags()).containsExactly("java", "数据结构");
    }

    @Test
    @DisplayName("问题编辑事件刷新可检索文本，重复投递不重复刷新")
    void questionEditedUpdatesSearchableTextOnce() {
        projector.on(posted("evt-posted-2"));
        QuestionEditedEvent edited = new QuestionEditedEvent("evt-edited-1", DiscoveryTestFixtures.NOW, QUESTION_ID,
                "红黑树插入与删除的失衡处理", "补充删除场景", List.of("java", "红黑树"));

        projector.on(edited);
        projector.on(edited);

        assertThat(index.operations()).containsExactly("insert:" + QUESTION_ID, "updateText:" + QUESTION_ID);
        assertThat(index.document(QUESTION_ID).title()).isEqualTo("红黑树插入与删除的失衡处理");
        assertThat(index.document(QUESTION_ID).tags()).containsExactly("java", "红黑树");
    }

    @Test
    @DisplayName("回答数计数器在事件重放时不会重复累加")
    void answerCountIsNotDoubleCounted() {
        AnswerSubmittedEvent event = new AnswerSubmittedEvent("evt-answer-1", DiscoveryTestFixtures.NOW, 5L,
                QUESTION_ID, 9L, AUTHOR_ID, "红黑树插入为什么失衡？");

        projector.on(event);
        projector.on(event);

        assertThat(index.answerCount(QUESTION_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("删除问题标记索引失效，删除回答只回落回答数")
    void contentDeletedHandlesQuestionAndAnswer() {
        projector.on(posted("evt-posted-3"));
        projector.on(new AnswerSubmittedEvent("evt-answer-2", DiscoveryTestFixtures.NOW, 6L, QUESTION_ID, 9L,
                AUTHOR_ID, "红黑树插入为什么失衡？"));

        projector.on(new ContentDeletedEvent("evt-del-answer", DiscoveryTestFixtures.NOW, "ANSWER", 6L, QUESTION_ID));
        assertThat(index.answerCount(QUESTION_ID)).isZero();
        assertThat(index.isDeleted(QUESTION_ID)).isFalse();

        projector.on(new ContentDeletedEvent("evt-del-question", DiscoveryTestFixtures.NOW, "QUESTION", QUESTION_ID,
                QUESTION_ID));
        assertThat(index.isDeleted(QUESTION_ID)).isTrue();
    }

    @Test
    @DisplayName("采纳事件在索引上标记已解决")
    void acceptedAnswerMarksQuestionSolved() {
        projector.on(posted("evt-posted-4"));
        projector.on(new AnswerAcceptedEvent("evt-accepted-1", DiscoveryTestFixtures.NOW, 6L, QUESTION_ID, 9L,
                AUTHOR_ID, AUTHOR_ID, "红黑树插入为什么失衡？"));

        assertThat(index.isAccepted(QUESTION_ID)).isTrue();
    }

    @Test
    @DisplayName("只有问题目标的投票才影响搜索得分，且按 new-old 计算增量")
    void onlyQuestionVotesAdjustScore() {
        projector.on(posted("evt-posted-5"));

        projector.on(new VoteCastEvent("evt-vote-q", DiscoveryTestFixtures.NOW, "QUESTION", QUESTION_ID, AUTHOR_ID,
                11L, QUESTION_ID, 0, 1));
        assertThat(index.score(QUESTION_ID)).isEqualTo(1);

        projector.on(new VoteCastEvent("evt-vote-a", DiscoveryTestFixtures.NOW, "ANSWER", 6L, AUTHOR_ID, 11L,
                QUESTION_ID, 0, 1));
        assertThat(index.score(QUESTION_ID)).isEqualTo(1);

        // 赞改踩：new(0) - old(1) = -1
        projector.on(new VoteCastEvent("evt-vote-q2", DiscoveryTestFixtures.NOW, "QUESTION", QUESTION_ID, AUTHOR_ID,
                11L, QUESTION_ID, 1, 0));
        assertThat(index.score(QUESTION_ID)).isZero();
    }

    @Test
    @DisplayName("悬赏开启、发放、到期关闭依次切换搜索标记")
    void bountyLifecycleTogglesOpenFlag() {
        projector.on(posted("evt-posted-6"));

        projector.on(new BountyOpenedEvent("evt-bounty-open", DiscoveryTestFixtures.NOW, 3L, QUESTION_ID, AUTHOR_ID,
                50, DiscoveryTestFixtures.NOW));
        assertThat(index.isBountyOpen(QUESTION_ID)).isTrue();

        projector.on(new BountyAwardedEvent("evt-bounty-award", DiscoveryTestFixtures.NOW, 3L, QUESTION_ID,
                AUTHOR_ID, 9L, 50));
        assertThat(index.isBountyOpen(QUESTION_ID)).isFalse();

        projector.on(new BountyOpenedEvent("evt-bounty-open-2", DiscoveryTestFixtures.NOW, 4L, QUESTION_ID, AUTHOR_ID,
                20, DiscoveryTestFixtures.NOW));
        projector.on(new BountyClosedEvent("evt-bounty-closed", DiscoveryTestFixtures.NOW, 4L, QUESTION_ID,
                AUTHOR_ID, 20));
        assertThat(index.isBountyOpen(QUESTION_ID)).isFalse();
    }

    @Test
    @DisplayName("全部 9 类事件被重复投递时，每个投影操作都只执行一次")
    void everyHandlerIsIdempotentUnderRedelivery() {
        QuestionPostedEvent posted = posted("idem-posted");
        QuestionEditedEvent edited = new QuestionEditedEvent("idem-edited", DiscoveryTestFixtures.NOW, QUESTION_ID,
                "红黑树插入与删除的失衡处理", "补充删除场景", List.of("java", "红黑树"));
        AnswerSubmittedEvent answer = new AnswerSubmittedEvent("idem-answer", DiscoveryTestFixtures.NOW, 6L,
                QUESTION_ID, 9L, AUTHOR_ID, "红黑树插入为什么失衡？");
        AnswerAcceptedEvent accepted = new AnswerAcceptedEvent("idem-accepted", DiscoveryTestFixtures.NOW, 6L,
                QUESTION_ID, 9L, AUTHOR_ID, AUTHOR_ID, "红黑树插入为什么失衡？");
        VoteCastEvent vote = new VoteCastEvent("idem-vote", DiscoveryTestFixtures.NOW, "QUESTION", QUESTION_ID,
                AUTHOR_ID, 11L, QUESTION_ID, 0, 1);
        BountyOpenedEvent bountyOpened = new BountyOpenedEvent("idem-bounty-open", DiscoveryTestFixtures.NOW, 3L,
                QUESTION_ID, AUTHOR_ID, 50, DiscoveryTestFixtures.NOW);
        BountyAwardedEvent bountyAwarded = new BountyAwardedEvent("idem-bounty-award", DiscoveryTestFixtures.NOW, 3L,
                QUESTION_ID, AUTHOR_ID, 9L, 50);
        BountyOpenedEvent bountyOpenedAgain = new BountyOpenedEvent("idem-bounty-open-2", DiscoveryTestFixtures.NOW, 4L,
                QUESTION_ID, AUTHOR_ID, 20, DiscoveryTestFixtures.NOW);
        BountyClosedEvent bountyClosed = new BountyClosedEvent("idem-bounty-closed", DiscoveryTestFixtures.NOW, 4L,
                QUESTION_ID, AUTHOR_ID, 20);
        ContentDeletedEvent answerDeleted = new ContentDeletedEvent("idem-del-answer", DiscoveryTestFixtures.NOW,
                "ANSWER", 6L, QUESTION_ID);
        ContentDeletedEvent questionDeleted = new ContentDeletedEvent("idem-del-question", DiscoveryTestFixtures.NOW,
                "QUESTION", QUESTION_ID, QUESTION_ID);

        List<Runnable> replays = List.of(
                () -> { projector.on(posted); projector.on(posted); },
                () -> { projector.on(edited); projector.on(edited); },
                () -> { projector.on(answer); projector.on(answer); },
                () -> { projector.on(accepted); projector.on(accepted); },
                () -> { projector.on(vote); projector.on(vote); },
                () -> { projector.on(bountyOpened); projector.on(bountyOpened); },
                () -> { projector.on(bountyAwarded); projector.on(bountyAwarded); },
                () -> { projector.on(bountyOpenedAgain); projector.on(bountyOpenedAgain); },
                () -> { projector.on(bountyClosed); projector.on(bountyClosed); },
                () -> { projector.on(answerDeleted); projector.on(answerDeleted); },
                () -> { projector.on(questionDeleted); projector.on(questionDeleted); });
        replays.forEach(Runnable::run);

        // 11 次投影操作 = 11 次首次处理；任一处理器缺幂等守卫就会多出重复条目
        assertThat(index.operations()).containsExactly(
                "insert:" + QUESTION_ID,
                "updateText:" + QUESTION_ID,
                "answerCount:" + QUESTION_ID + ":1",
                "accepted:" + QUESTION_ID,
                "score:" + QUESTION_ID + ":1",
                "bounty:" + QUESTION_ID + ":true",
                "bounty:" + QUESTION_ID + ":false",
                "bounty:" + QUESTION_ID + ":true",
                "bounty:" + QUESTION_ID + ":false",
                "answerCount:" + QUESTION_ID + ":-1",
                "deleted:" + QUESTION_ID);
        assertThat(index.answerCount(QUESTION_ID)).isZero();
    }
}
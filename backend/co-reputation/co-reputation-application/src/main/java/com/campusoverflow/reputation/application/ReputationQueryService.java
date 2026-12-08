package com.campusoverflow.reputation.application;

import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.reputation.domain.BadgeAward;
import com.campusoverflow.reputation.domain.BadgeRepository;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.LedgerRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import com.campusoverflow.shared.domain.ForbiddenException;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Actor;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReputationQueryService {

    private final ReputationAccountRepository accounts;
    private final LedgerRepository ledger;
    private final BadgeRepository badges;
    private final IdentityApi identity;

    public ReputationQueryService(ReputationAccountRepository accounts, LedgerRepository ledger,
                                  BadgeRepository badges, IdentityApi identity) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.badges = badges;
        this.identity = identity;
    }

    /** 声誉档案：声誉值与徽章公开；悬赏积分仅本人（或管理员）可见，他人查看时为 null。 */
    public ReputationProfileView profile(long userId, Actor viewerOrNull) {
        ReputationAccount account = accounts.findByUserId(userId).orElse(null);
        boolean pointsVisible = viewerOrNull != null && (viewerOrNull.is(userId) || viewerOrNull.isAdmin());
        String displayName = identity.findUser(userId).map(UserSummary::displayName)
                .orElse("用户" + userId);
        List<BadgeAward> awards = badges.findByUser(userId);
        List<ReputationProfileView.BadgeView> badgeViews = awards.stream()
                .map(award -> new ReputationProfileView.BadgeView(award.type().name(),
                        award.type().displayName(), award.type().description(), award.awardedAt()))
                .toList();
        int reputation = account == null ? 0 : account.reputation().intValue();
        Integer availablePoints = pointsVisible ? (account == null ? 0 : account.availablePoints()) : null;
        Integer frozenPoints = pointsVisible ? (account == null ? 0 : account.frozenPoints()) : null;
        return new ReputationProfileView(userId, displayName, reputation, availablePoints, frozenPoints, badgeViews);
    }

    /** 声誉流水属于个人数据：仅本人与管理员可查看。 */
    public PageResult<LedgerEntryView> ledger(long userId, Actor viewer, PageRequest page) {
        if (viewer == null || (!viewer.is(userId) && !viewer.isAdmin())) {
            throw new ForbiddenException("REP-3002", "只能查看自己的声誉流水");
        }
        PageResult<LedgerEntry> entries = this.ledger.findByUser(userId, page);
        return entries.map(entry -> new LedgerEntryView(entry.id(), entry.reason().name(),
                entry.reason().label(), entry.delta(), entry.refType(), entry.refId(), entry.createdAt()));
    }
}

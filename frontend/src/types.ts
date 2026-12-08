export type Role = 'STUDENT' | 'TA' | 'TEACHER' | 'ADMIN';

export interface Author { id: number; displayName: string; role: string; verified: boolean }
export interface Page<T> { items: T[]; total: number; page: number; size: number }

export interface Me {
  id: number; username: string; displayName: string; email: string; role: Role;
  verified: boolean; college?: string; className?: string;
  courses: { id: number; code: string; name: string; term: string; teacherName: string }[];
}

export interface QuestionSummary {
  id: number; title: string; excerpt: string; tags: string[]; courseId?: number;
  author: Author; score: number; answerCount: number;
  /** 搜索结果（Discovery 读模型）不返回浏览数，列表页按需降级显示 */
  viewCount?: number;
  accepted: boolean; createdAt: string;
}

export interface Comment { id: number; author: Author; parentId?: number; body: string; createdAt: string }

export interface Answer {
  id: number; body: string; bodyHtml: string; author: Author; score: number; accepted: boolean;
  endorsedBy?: Author; myVote: number; canEdit: boolean; createdAt: string; comments: Comment[];
}

export interface QuestionDetail {
  id: number; title: string; body: string; bodyHtml: string; tags: string[];
  course?: { id: number; code: string; name: string };
  author: Author; score: number; answerCount: number; viewCount: number; acceptedAnswerId?: number;
  myVote: number; createdAt: string;
  permissions: { canEdit: boolean; canDelete: boolean; canAccept: boolean; canManage: boolean };
  comments: Comment[]; answers: Answer[];
}

export interface SearchResult extends QuestionSummary { bountyOpen: boolean }

/** 相关问题：similarity 由后端按标签 Jaccard 相似度算好，前端只做展示。 */
export interface RelatedQuestion {
  id: number; title: string; answerCount: number; accepted: boolean; similarity: number;
}
export interface LeaderboardEntry { rank: number; userId: number; displayName: string; verified: boolean; score: number }
export type NotificationType =
  | 'ANSWER_RECEIVED' | 'ANSWER_ACCEPTED' | 'ANSWER_ENDORSED' | 'MENTIONED' | 'BOUNTY_AWARDED' | 'BADGE_AWARDED';

export interface Notification {
  id: number; type: NotificationType | string; title: string; link: string; read: boolean; createdAt: string;
}
export interface ReputationProfile {
  userId: number; displayName: string; reputation: number; availablePoints?: number; frozenPoints?: number;
  badges: { code: string; name: string; description: string; awardedAt: string }[];
}

/** 悬赏：OPEN → AWARDED（采纳结算）/ EXPIRED（到期或用发起人自己的回答结算后退款）。 */
export interface BountyView {
  id: number; questionId: number; sponsorId: number; sponsorName: string; points: number;
  status: 'OPEN' | 'AWARDED' | 'EXPIRED';
  createdAt: string; expiresAt: string; winnerId?: number; answerId?: number;
}

export interface LedgerEntry {
  id: number; reason: string; reasonLabel: string; delta: number;
  refType?: string; refId: number; createdAt: string;
}

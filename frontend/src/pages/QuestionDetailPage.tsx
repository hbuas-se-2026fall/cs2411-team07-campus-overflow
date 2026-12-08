import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { friendlyError } from '../errors';
import { MarkdownEditor } from '../components/MarkdownEditor';
import { SkeletonDetail } from '../components/Skeleton';
import { renderMentionText } from '../markdown';
import type { BountyView, QuestionDetail, RelatedQuestion } from '../types';

export function QuestionDetailPage() {
  const { id } = useParams();
  const questionId = Number(id);
  const { me } = useAuth();
  const [q, setQ] = useState<QuestionDetail | null>(null);
  const [related, setRelated] = useState<RelatedQuestion[]>([]);
  const [loading, setLoading] = useState(true);
  const [draft, setDraft] = useState('');
  const [error, setError] = useState('');
  // 回答编辑态：正在编辑的回答 id 与草稿
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editDraft, setEditDraft] = useState('');
  // 问题编辑态
  const [editingQuestion, setEditingQuestion] = useState(false);
  const [questionDraft, setQuestionDraft] = useState({ title: '', body: '', tags: '' });
  // 悬赏：当前悬赏、对话框表单与倒计时时钟
  const [bounty, setBounty] = useState<BountyView | null>(null);
  const [bountyDialogOpen, setBountyDialogOpen] = useState(false);
  const [bountyForm, setBountyForm] = useState({ points: 50, days: 7 });
  const [bountyError, setBountyError] = useState('');
  const [bountySaving, setBountySaving] = useState(false);
  const [nowTs, setNowTs] = useState(() => Date.now());

  const load = useCallback(() => {
    setLoading(true);
    api.question(questionId)
      .then((detail) => { setQ(detail); setLoading(false); })
      .catch((e) => { setError(friendlyError(e)); setLoading(false); });
  }, [questionId]);

  const loadBounty = useCallback(() => {
    api.bountyLatest(questionId).then(setBounty).catch(() => setBounty(null));
  }, [questionId]);

  useEffect(() => {
    load();
    loadBounty();
    api.related(questionId).then(setRelated).catch(() => undefined);
  }, [load, loadBounty, questionId]);

  // 悬赏进行中时每秒刷新倒计时（组件卸载或悬赏结束时清理定时器）
  useEffect(() => {
    if (!bounty || bounty.status !== 'OPEN') return;
    const timer = setInterval(() => setNowTs(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [bounty]);

  const act = (fn: () => Promise<unknown>) => fn().then(load).catch((e) => setError(friendlyError(e)));

  if (!q) {
    if (loading) {
      return (
        <div className="layout">
          <article><SkeletonDetail /></article>
        </div>
      );
    }
    return (
      <p className="error">
        {error || '问题加载失败'}
        <button className="link" onClick={load}>重试</button>
      </p>
    );
  }

  const canManage = q.permissions.canManage;

  const openBounty = () => {
    if (bountyForm.points < 10 || bountyForm.points > 500) {
      setBountyError('悬赏积分必须在 10–500 之间');
      return;
    }
    if (bountyForm.days < 1 || bountyForm.days > 14) {
      setBountyError('悬赏期限必须在 1–14 天之间');
      return;
    }
    setBountySaving(true);
    api.bounty(q.id, bountyForm.points, bountyForm.days)
      .then(() => {
        setBountyDialogOpen(false);
        setBountyError('');
        loadBounty();
      })
      .catch((e) => setBountyError(friendlyError(e)))
      .finally(() => setBountySaving(false));
  };

  return (
    <div className="layout">
      <article>
        {/* 问题编辑：仅作者或课程管理者可见（后端仍会在领域层再校验一次） */}
        {editingQuestion ? (
          <section className="answer-form">
            <h3>编辑问题</h3>
            <input
              value={questionDraft.title}
              onChange={(e) => setQuestionDraft({ ...questionDraft, title: e.target.value })}
              placeholder="标题（10–150 字）"
            />
            <MarkdownEditor
              rows={8}
              value={questionDraft.body}
              onChange={(body) => setQuestionDraft({ ...questionDraft, body })}
            />
            <input
              value={questionDraft.tags}
              onChange={(e) => setQuestionDraft({ ...questionDraft, tags: e.target.value })}
              placeholder="标签，用英文逗号分隔，1–5 个"
            />
            <div className="actions">
              <button className="primary" onClick={() => act(async () => {
                await api.editQuestion(q.id, {
                  courseId: q.course?.id,
                  title: questionDraft.title,
                  body: questionDraft.body,
                  tags: questionDraft.tags.split(',').map((t) => t.trim()).filter(Boolean),
                });
                setEditingQuestion(false);
              })}>保存修改
              </button>
              <button className="link" onClick={() => setEditingQuestion(false)}>取消</button>
            </div>
          </section>
        ) : (
          <>
            <h1>{q.title}</h1>
            <p className="muted">
              <Link to={`/users/${q.author.id}/reputation`}>{q.author.displayName}</Link>
              {q.author.verified && <span className="verified" title="已认证">✔</span>}
              · {new Date(q.createdAt).toLocaleString('zh-CN')} · {q.viewCount} 次浏览
              {q.course && <> · 课程 {q.course.name}</>}
            </p>
            {(q.permissions.canEdit || q.permissions.canDelete) && (
              <div className="actions">
                {q.permissions.canEdit && (
                  <button className="link" onClick={() => {
                    setQuestionDraft({ title: q.title, body: q.body, tags: q.tags.join(', ') });
                    setEditingQuestion(true);
                  }}>编辑问题
                  </button>
                )}
                {q.permissions.canDelete && (
                  <button className="link" onClick={() => {
                    if (confirm('确定删除这个问题？删除后不可恢复。')) act(() => api.deleteQuestion(q.id));
                  }}>删除问题
                  </button>
                )}
              </div>
            )}
          </>
        )}

        <div className="post">
          <div className="votebox">
            <button disabled={!me} onClick={() => act(() => api.vote('QUESTION', q.id, q.myVote === 1 ? 0 : 1))}>▲</button>
            <b>{q.score}</b>
            <button disabled={!me} onClick={() => act(() => api.vote('QUESTION', q.id, q.myVote === -1 ? 0 : -1))}>▼</button>
          </div>
          <div className="body">
            {/* 正文由后端渲染并经 commonmark + OWASP Sanitizer 双重净化 */}
            <div dangerouslySetInnerHTML={{ __html: q.bodyHtml }} />
            <div className="tagrow">{q.tags.map((t) => <span key={t} className="tag">{t}</span>)}</div>
            <CommentList comments={q.comments} targetType="QUESTION" targetId={q.id} onDone={load} canComment={!!me} />
            <BountyPanel
              bounty={bounty}
              canManage={canManage}
              now={nowTs}
              onOpen={() => { setBountyError(''); setBountyDialogOpen(true); }}
            />
          </div>
        </div>

        <h2>{q.answerCount} 个回答</h2>
        {q.answers.map((a) => (
          <div className={`post ${q.acceptedAnswerId === a.id ? 'is-accepted' : ''}`} key={a.id} id={`answer-${a.id}`}>
            <div className="votebox">
              <button disabled={!me} onClick={() => act(() => api.vote('ANSWER', a.id, a.myVote === 1 ? 0 : 1))}>▲</button>
              <b>{a.score}</b>
              <button disabled={!me} onClick={() => act(() => api.vote('ANSWER', a.id, a.myVote === -1 ? 0 : -1))}>▼</button>
              {q.acceptedAnswerId === a.id && <span className="check-mark" title="已采纳">✔</span>}
            </div>
            <div className="body">
              {editingId === a.id ? (
                <div className="answer-form">
                  <MarkdownEditor
                    rows={6}
                    value={editDraft}
                    onChange={setEditDraft}
                    placeholder="修改回答内容，支持 Markdown 与 Java/SQL 代码块"
                  />
                  <div className="actions">
                    <button className="primary" onClick={() => act(async () => {
                      await api.editAnswer(a.id, editDraft);
                      setEditingId(null);
                    })}>保存修改
                    </button>
                    <button className="link" onClick={() => setEditingId(null)}>取消</button>
                  </div>
                </div>
              ) : (
                <div dangerouslySetInnerHTML={{ __html: a.bodyHtml }} />
              )}
              <p className="muted">
                <Link to={`/users/${a.author.id}/reputation`}>{a.author.displayName}</Link>
                {a.endorsedBy && <span className="endorsed">教师认证 · {a.endorsedBy.displayName}</span>}
                · {new Date(a.createdAt).toLocaleString('zh-CN')}
              </p>
              <div className="actions">
                {q.permissions.canAccept && !q.acceptedAnswerId &&
                  <button onClick={() => act(() => api.accept(q.id, a.id))}>采纳此回答</button>}
                {canManage && !a.endorsedBy && <button onClick={() => act(() => api.endorse(a.id))}>教师认证</button>}
                {/* a.canEdit 由后端按"作者本人或课程管理者"计算 */}
                {a.canEdit && editingId !== a.id && (
                  <button className="link" onClick={() => { setEditingId(a.id); setEditDraft(a.body); }}>编辑回答</button>
                )}
                {a.canEdit && (
                  <button className="link" onClick={() => {
                    if (confirm('确定删除这条回答？删除后不可恢复。')) act(() => api.deleteAnswer(a.id));
                  }}>删除回答
                  </button>
                )}
              </div>
              <CommentList comments={a.comments} targetType="ANSWER" targetId={a.id} onDone={load} canComment={!!me} />
            </div>
          </div>
        ))}

        {me ? (
          <section className="answer-form">
            <h3>写回答</h3>
            <MarkdownEditor
              rows={8}
              value={draft}
              onChange={setDraft}
              placeholder="支持 Markdown：```java 代码块```、**粗体**、> 引用；右侧实时预览"
            />
            <p className="muted md-hint">提示：代码块标注语言（java / sql / bash）才会高亮；在评论里用 @昵称 可以提醒对方。</p>
            <button className="primary" onClick={() => act(async () => {
              await api.answer(q.id, draft);
              setDraft('');
            })}>提交回答
            </button>
          </section>
        ) : <p className="muted"><Link to="/login">登录</Link>后可以回答与投票。</p>}
        {error && <p className="error">{error}</p>}

        {/* 悬赏对话框：替代 window.prompt()，带范围校验与积分冻结说明 */}
        {bountyDialogOpen && (
          <div className="modal-backdrop" onClick={() => { if (!bountySaving) setBountyDialogOpen(false); }}>
            <div className="modal" onClick={(e) => e.stopPropagation()}>
              <h3>发起悬赏</h3>
              <label>
                悬赏积分（10–500）
                <input
                  type="number"
                  min={10}
                  max={500}
                  step={10}
                  value={bountyForm.points}
                  onChange={(e) => setBountyForm({ ...bountyForm, points: Number(e.target.value) })}
                />
              </label>
              <label>
                悬赏期限（1–14 天）
                <input
                  type="number"
                  min={1}
                  max={14}
                  value={bountyForm.days}
                  onChange={(e) => setBountyForm({ ...bountyForm, days: Number(e.target.value) })}
                />
              </label>
              <p className="muted">
                发起后立即冻结 {Number.isFinite(bountyForm.points) ? bountyForm.points : 0} 积分；
                采纳他人回答后自动结算给回答者，到期未采纳则自动退回。
              </p>
              {bountyError && <p className="error">{bountyError}</p>}
              <div className="actions">
                <button className="primary" disabled={bountySaving} onClick={openBounty}>
                  {bountySaving ? '提交中…' : '确认发起'}
                </button>
                <button className="link" disabled={bountySaving} onClick={() => setBountyDialogOpen(false)}>取消</button>
              </div>
            </div>
          </div>
        )}
      </article>

      <aside>
        <h3>相关问题</h3>
        <ul className="plain related-list">
          {related.map((r) => (
            <li key={r.id}>
              <Link to={`/questions/${r.id}`}>{r.title}</Link>
              <div className="related-meta">
                <span className={`similarity ${r.similarity >= 0.5 ? 'high' : ''}`}>
                  相似度 {Math.round(r.similarity * 100)}%
                </span>
                <span className="muted">
                  {r.answerCount} 回答{r.accepted ? ' · 已解决' : ''}
                </span>
              </div>
            </li>
          ))}
          {related.length === 0 && <li className="muted">暂无（问题标签为空或没有相同标签的提问）</li>}
        </ul>
      </aside>
    </div>
  );
}

function CommentList({ comments, targetType, targetId, onDone, canComment }: {
  comments: { id: number; author: { displayName: string }; parentId?: number; body: string; createdAt: string }[];
  targetType: 'QUESTION' | 'ANSWER';
  targetId: number;
  onDone: () => void;
  canComment: boolean;
}) {
  const [text, setText] = useState('');
  const [open, setOpen] = useState(false);
  const [replyTo, setReplyTo] = useState<number | null>(null);
  const [error, setError] = useState('');

  const submit = () => api.comment(targetType, targetId, text, replyTo ?? undefined)
    .then(() => { setText(''); setReplyTo(null); setOpen(false); setError(''); onDone(); })
    .catch((e) => setError(friendlyError(e)));

  return (
    <div className="comments">
      {comments.map((c) => (
        <div className="comment" key={c.id} style={c.parentId ? { marginLeft: '1.5rem' } : undefined}>
          <span dangerouslySetInnerHTML={{ __html: renderMentionText(c.body) }} />
          <span className="muted"> — {c.author.displayName}</span>
          {/* 只允许对一级评论回复：二级回复不能再挂子回复（后端 QA-0403 兜底） */}
          {canComment && !c.parentId && (
            <button className="link" onClick={() => { setReplyTo(c.id); setOpen(true); }}>
              回复
            </button>
          )}
        </div>
      ))}
      {canComment && (open ? (
        <div className="comment-form">
          {replyTo !== null && <span className="muted">回复 #{replyTo}：</span>}
          <input value={text} onChange={(e) => setText(e.target.value)} placeholder="评论，可用 @昵称 提醒他人" />
          <button onClick={submit}>发表</button>
          <button className="link" onClick={() => { setOpen(false); setReplyTo(null); setText(''); setError(''); }}>
            取消
          </button>
        </div>
      ) : <button className="link" onClick={() => setOpen(true)}>添加评论</button>)}
      {error && <p className="error">{error}</p>}
    </div>
  );
}

const BOUNTY_STATUS_LABELS: Record<BountyView['status'], string> = {
  OPEN: '进行中',
  AWARDED: '已结算',
  EXPIRED: '已结束',
};

/** 距离到期时间文本：按天/时/分/秒逐级展示。 */
function remainingText(expiresAt: string, now: number): string {
  const ms = new Date(expiresAt).getTime() - now;
  if (ms <= 0) return '已到期，等待自动退款';
  const days = Math.floor(ms / 86_400_000);
  const hours = Math.floor((ms % 86_400_000) / 3_600_000);
  const minutes = Math.floor((ms % 3_600_000) / 60_000);
  const seconds = Math.floor((ms % 60_000) / 1000);
  if (days > 0) return `剩余 ${days} 天 ${hours} 时`;
  if (hours > 0) return `剩余 ${hours} 时 ${minutes} 分 ${seconds} 秒`;
  return `剩余 ${minutes} 分 ${seconds} 秒`;
}

/** 问题详情页的悬赏区域：状态、倒计时与“发起悬赏”入口。 */
function BountyPanel({ bounty, canManage, now, onOpen }: {
  bounty: BountyView | null;
  canManage: boolean;
  now: number;
  onOpen: () => void;
}) {
  if (!bounty && !canManage) return null;
  // 同一问题同一时间只允许一个进行中的悬赏：已结束时可以再次发起
  const canOpenNew = canManage && (!bounty || bounty.status !== 'OPEN');
  return (
    <div className="bounty-box">
      {bounty ? (
        <>
          <div className="bounty-head">
            <span className="bounty-points">悬赏 {bounty.points} 分</span>
            <span className={`bounty-status ${bounty.status.toLowerCase()}`}>{BOUNTY_STATUS_LABELS[bounty.status]}</span>
            {bounty.status === 'OPEN' && (
              <span className="countdown" title="每秒钟刷新">⏳ {remainingText(bounty.expiresAt, now)}</span>
            )}
          </div>
          <p className="muted">
            发起人 {bounty.sponsorName} · 截止 {new Date(bounty.expiresAt).toLocaleString('zh-CN')}
            {bounty.status === 'AWARDED' && bounty.winnerId ? ` · 已由用户 #${bounty.winnerId} 赢得` : ''}
            {bounty.status === 'EXPIRED' ? ' · 冻结积分已退回发起人' : ''}
          </p>
        </>
      ) : <p className="muted">这个问题还没有悬赏，采纳他人回答即可获得额外积分。</p>}
      {canOpenNew && <button className="link" onClick={onOpen}>发起悬赏</button>}
    </div>
  );
}

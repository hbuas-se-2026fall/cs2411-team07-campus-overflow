import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { Pager } from '../components/Pager';
import { SkeletonRows } from '../components/Skeleton';
import { useAsyncData } from '../hooks/useAsyncData';
import type { Notification } from '../types';

const PAGE_SIZE = 20;

/** 通知类型 → 中文标签，答辩演示时一眼能看出通知来源。 */
const TYPE_LABELS: Record<string, string> = {
  ANSWER_RECEIVED: '新回答',
  ANSWER_ACCEPTED: '回答被采纳',
  ANSWER_ENDORSED: '教师认证',
  MENTIONED: '被 @ 提及',
  BOUNTY_AWARDED: '悬赏结算',
  BADGE_AWARDED: '获得徽章',
};

/**
 * 通知中心。
 * Sprint4 打磨点：
 * - 单条点击即标记已读（后端有 POST /notifications/{id}/read，之前只做了全部已读）
 * - 未读用左侧色条 + 加粗区分，不再只靠灰色文字
 * - 分页、骨架屏、加载失败重试
 */
export function NotificationsPage() {
  const [page, setPage] = useState(1);
  const [actionError, setActionError] = useState('');
  const [saving, setSaving] = useState(false);

  const list = useAsyncData(() => api.notifications(page, PAGE_SIZE), [page]);
  const unread = useAsyncData(() => api.unreadCount(), [page]);

  /** 乐观更新单条已读，失败再回滚（重新拉一次）。 */
  const markOne = (n: Notification) => {
    if (n.read) return;
    list.setData((prev) => (prev
      ? { ...prev, items: prev.items.map((item) => (item.id === n.id ? { ...item, read: true } : item)) }
      : prev));
    unread.setData((prev) => (prev ? { count: Math.max(0, prev.count - 1) } : prev));
    api.readNotification(n.id).catch(() => {
      setActionError('标记已读失败，请稍后重试');
      list.reload();
      unread.reload();
    });
  };

  const markAll = () => {
    setSaving(true);
    setActionError('');
    api.readAll()
      .then(() => { list.reload(); unread.reload(); })
      .catch((e: unknown) => setActionError(e instanceof Error ? e.message : '操作失败'))
      .finally(() => setSaving(false));
  };

  return (
    <div className="form-page">
      <div className="rep-headline">
        <h1>通知</h1>
        <span className="muted">
          未读 {unread.data?.count ?? 0} 条
          <button className="link" disabled={saving} onClick={markAll}>
            {saving ? '处理中…' : '全部标记为已读'}
          </button>
        </span>
      </div>

      {actionError && <p className="error">{actionError}</p>}
      {list.loading && <SkeletonRows rows={5} />}
      {!list.loading && list.error && (
        <p className="error">
          {list.error} <button className="link" onClick={list.reload}>重试</button>
        </p>
      )}

      {!list.loading && !list.error && list.data && (
        <>
          <ul className="plain notif-list">
            {list.data.items.map((n) => (
              <li key={n.id} className={n.read ? 'read' : 'unread'}>
                <span className="notif-type">{TYPE_LABELS[n.type] ?? n.type}</span>
                <Link to={n.link || '/'} className="notif-title" onClick={() => markOne(n)}>{n.title}</Link>
                <span className="muted notif-time">{new Date(n.createdAt).toLocaleString('zh-CN')}</span>
              </li>
            ))}
            {list.data.items.length === 0 && <li className="muted">暂时没有通知，提问被回答或被采纳后会出现在这里。</li>}
          </ul>
          <Pager page={page} total={list.data.total} size={PAGE_SIZE} onChange={setPage} />
        </>
      )}
    </div>
  );
}
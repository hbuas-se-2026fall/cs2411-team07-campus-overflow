import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { friendlyError } from '../errors';
import type { LedgerEntry, Page, ReputationProfile } from '../types';

/** 个人声誉主页（PB-29）：声誉值、积分（仅本人/管理员）、徽章墙与声誉流水分页。 */
export function ReputationPage() {
  const { id } = useParams();
  const userId = Number(id);
  const { me } = useAuth();
  const [profile, setProfile] = useState<ReputationProfile | null>(null);
  const [ledger, setLedger] = useState<Page<LedgerEntry> | null>(null);
  const [page, setPage] = useState(1);
  const [error, setError] = useState('');

  // 流水属于个人数据：仅本人与管理员可看（后端 REP-3002 兜底）
  const canSeeLedger = !!me && (me.id === userId || me.role === 'ADMIN');

  useEffect(() => {
    setProfile(null);
    setPage(1);
    api.reputation(userId).then(setProfile).catch((e) => setError(friendlyError(e)));
  }, [userId]);

  useEffect(() => {
    if (!canSeeLedger) {
      setLedger(null);
      return;
    }
    api.ledger(userId, page).then(setLedger).catch((e) => setError(friendlyError(e)));
  }, [canSeeLedger, userId, page]);

  if (error && !profile) return <p className="error">{error}</p>;
  if (!profile) return <p className="muted">加载中…</p>;

  const totalPages = ledger ? Math.max(1, Math.ceil(ledger.total / ledger.size)) : 1;

  return (
    <div className="form-page">
      <div className="rep-headline">
        <div>
          <h1>{profile.displayName}{me?.id === userId && <span className="muted">（我）</span>}</h1>
          <p className="muted">
            声誉 <b className="rep-score">{profile.reputation}</b>
            {typeof profile.availablePoints === 'number' && (
              <> · 可用悬赏积分 {profile.availablePoints} · 冻结 {profile.frozenPoints ?? 0}</>
            )}
          </p>
        </div>
      </div>

      <section>
        <h2>徽章墙（{profile.badges.length}）</h2>
        {profile.badges.length === 0 ? (
          <p className="muted">还没有徽章。回答被采纳、获得教师认证或声誉达到里程碑时会自动点亮。</p>
        ) : (
          <ul className="badge-wall">
            {profile.badges.map((badge) => (
              <li className="badge-card" key={badge.code}>
                <span className="badge-name">{badge.name}</span>
                <span className="badge-desc">{badge.description}</span>
                <span className="muted">{new Date(badge.awardedAt).toLocaleDateString('zh-CN')}</span>
              </li>
            ))}
          </ul>
        )}
      </section>

      {canSeeLedger ? (
        <section>
          <h2>声誉流水</h2>
          {ledger && ledger.items.length > 0 ? (
            <>
              <table className="board">
                <thead><tr><th>时间</th><th>原因</th><th>变化</th></tr></thead>
                <tbody>
                  {ledger.items.map((entry) => (
                    <tr key={entry.id}>
                      <td>{new Date(entry.createdAt).toLocaleString('zh-CN')}</td>
                      <td>{entry.reasonLabel}</td>
                      <td className={entry.delta >= 0 ? 'delta-up' : 'delta-down'}>
                        {entry.delta > 0 ? `+${entry.delta}` : entry.delta}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <div className="pager">
                <button disabled={page <= 1} onClick={() => setPage(page - 1)}>上一页</button>
                <span className="muted">第 {page} / {totalPages} 页，共 {ledger.total} 条</span>
                <button disabled={page >= totalPages} onClick={() => setPage(page + 1)}>下一页</button>
              </div>
            </>
          ) : <p className="muted">还没有流水。</p>}
        </section>
      ) : (
        <p className="muted">声誉流水仅本人可见。</p>
      )}
      {error && <p className="error">{error}</p>}
    </div>
  );
}

import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';
import { Pager } from '../components/Pager';
import { SkeletonLine, SkeletonList } from '../components/Skeleton';
import { useAsyncData } from '../hooks/useAsyncData';
import type { Page, QuestionSummary, SearchResult } from '../types';

const PAGE_SIZE = 10;

/**
 * 问题列表 / 搜索页。
 * Sprint4 的体验打磨点：
 * - 输入防抖 300ms，避免每敲一个字就打一次全文检索
 * - 翻页与筛选联动（换筛选条件自动回到第 1 页）
 * - 加载中显示骨架屏，加载失败给出「重试」而不是一片空白
 * - 搜索结果不返回浏览量，按需降级显示，不再渲染空字段
 */
export function QuestionListPage() {
  const { me } = useAuth();
  const [keyword, setKeyword] = useState('');
  const [debounced, setDebounced] = useState('');
  const [activeTag, setActiveTag] = useState<string | undefined>();
  const [sort, setSort] = useState('newest');
  const [unanswered, setUnanswered] = useState(false);
  const [bountyOnly, setBountyOnly] = useState(false);
  const [page, setPage] = useState(1);

  // 输入防抖：停止输入 300ms 后才真正触发检索
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(keyword.trim()), 300);
    return () => clearTimeout(timer);
  }, [keyword]);

  // 筛选条件一变就回到第一页，否则会停留在越界页码上显示空列表
  useEffect(() => {
    setPage(1);
  }, [debounced, activeTag, sort, unanswered, bountyOnly]);

  const tagList = useAsyncData(() => api.popularTags(), []);
  const searching = debounced !== '' || !!activeTag || unanswered || bountyOnly || sort !== 'newest';

  const result = useAsyncData<Page<QuestionSummary | SearchResult>>(
    () => (searching
      ? api.search(debounced, { tag: activeTag, sort, unanswered, bounty: bountyOnly, page, size: PAGE_SIZE })
      : api.questions(page, undefined, PAGE_SIZE)),
    [searching, debounced, activeTag, sort, unanswered, bountyOnly, page],
  );

  const hasFilter = !!activeTag || unanswered || bountyOnly || sort !== 'newest';
  const clearAll = () => {
    setActiveTag(undefined);
    setSort('newest');
    setUnanswered(false);
    setBountyOnly(false);
    setKeyword('');
  };

  return (
    <div className="layout">
      <section>
        <div className="toolbar">
          <input
            placeholder="搜索问题（支持中文全文检索，回车立即搜索）"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            onKeyDown={(e) => { if (e.key === 'Enter') setDebounced(keyword.trim()); }}
          />
          <select value={sort} onChange={(e) => setSort(e.target.value)} aria-label="排序方式">
            <option value="newest">最新</option>
            <option value="active">最近活跃</option>
            <option value="hot">得分最高</option>
            <option value="relevance">相关度</option>
          </select>
          <label className="check">
            <input type="checkbox" checked={unanswered} onChange={(e) => setUnanswered(e.target.checked)} />
            仅看未回答
          </label>
          <label className="check">
            <input type="checkbox" checked={bountyOnly} onChange={(e) => setBountyOnly(e.target.checked)} />
            有悬赏
          </label>
          {me && <Link className="primary" to="/ask">我要提问</Link>}
        </div>

        {hasFilter && (
          <p className="chips">
            {activeTag && <span className="chip">标签：{activeTag}</span>}
            {unanswered && <span className="chip">仅未回答</span>}
            {bountyOnly && <span className="chip">仅悬赏</span>}
            {sort !== 'newest' && <span className="chip">排序：{sort === 'hot' ? '得分' : sort === 'active' ? '活跃' : '相关度'}</span>}
            <button className="link" onClick={clearAll}>清除全部筛选</button>
          </p>
        )}

        {result.loading && <SkeletonList rows={4} />}

        {!result.loading && result.error && (
          <p className="error">
            {result.error}{' '}
            <button className="link" onClick={result.reload}>重试</button>
          </p>
        )}

        {!result.loading && !result.error && result.data && (
          <>
            <p className="muted result-meta">
              {searching ? '搜索结果' : '全部问题'} · 共 {result.data.total} 条
              {result.data.total > PAGE_SIZE && ` · 每页 ${PAGE_SIZE} 条`}
            </p>

            <ul className="qlist">
              {result.data.items.map((q) => {
                const bountyOpen = 'bountyOpen' in q && q.bountyOpen;
                return (
                  <li key={q.id}>
                    <div className="stats">
                      <span><b>{q.score}</b> 票</span>
                      <span className={q.accepted ? 'accepted' : ''}><b>{q.answerCount}</b> 回答</span>
                      {typeof q.viewCount === 'number' && <span>{q.viewCount} 浏览</span>}
                    </div>
                    <div className="qmain">
                      <Link className="qtitle" to={`/questions/${q.id}`}>{q.title}</Link>
                      {bountyOpen && <span className="chip chip-bounty">悬赏中</span>}
                      <p className="excerpt">{q.excerpt}</p>
                      <div className="tagrow">
                        {q.tags.map((t) => (
                          <button key={t} className="tag" onClick={() => setActiveTag(t)}>{t}</button>
                        ))}
                        <span className="muted">
                          {q.author.displayName} · {new Date(q.createdAt).toLocaleString('zh-CN')}
                        </span>
                      </div>
                    </div>
                  </li>
                );
              })}
            </ul>

            {result.data.items.length === 0 && (
              <p className="muted">
                没有匹配的问题{searching ? '，换个关键词或清除筛选试试。' : '。'}
                {hasFilter && <button className="link" onClick={clearAll}>清除筛选</button>}
              </p>
            )}

            <Pager page={page} total={result.data.total} size={PAGE_SIZE} onChange={setPage} />
          </>
        )}
      </section>

      <aside>
        <h3>热门标签</h3>
        <div className="tagrow">
          {tagList.loading && (
            <>
              <SkeletonLine width="64px" />
              <SkeletonLine width="52px" />
              <SkeletonLine width="76px" />
            </>
          )}
          {tagList.data?.map((t) => (
            <button key={t.name} className="tag" onClick={() => setActiveTag(t.name)}>
              {t.name}<span className="count">{t.questionCount}</span>
            </button>
          ))}
          {!tagList.loading && (tagList.data?.length ?? 0) === 0 && <span className="muted">暂无标签</span>}
        </div>
        {tagList.error && <p className="muted">标签加载失败，稍后重试</p>}
      </aside>
    </div>
  );
}
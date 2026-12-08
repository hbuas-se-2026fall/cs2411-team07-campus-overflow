/**
 * 骨架屏：数据未返回时占位，避免页面在加载中"闪白"。
 * 纯 CSS 动画，不引入额外依赖。
 */

export function SkeletonLine({ width = '100%' }: { width?: string }) {
  return <div className="skeleton-line" style={{ width }} />;
}

/** 问题列表的骨架：一条 = 左侧统计列 + 右侧标题/摘要/标签。 */
export function SkeletonList({ rows = 4 }: { rows?: number }) {
  return (
    <ul className="qlist" aria-busy="true" aria-label="加载中">
      {Array.from({ length: rows }, (_, i) => (
        <li key={i} className="skeleton-card">
          <div className="skeleton-stats">
            <SkeletonLine width="40px" />
            <SkeletonLine width="52px" />
            <SkeletonLine width="34px" />
          </div>
          <div className="skeleton-main">
            <SkeletonLine width={i % 2 === 0 ? '62%' : '48%'} />
            <SkeletonLine width="92%" />
            <SkeletonLine width="76%" />
            <div className="tagrow">
              <SkeletonLine width="56px" />
              <SkeletonLine width="72px" />
            </div>
          </div>
        </li>
      ))}
    </ul>
  );
}

/** 详情页骨架：标题 + 正文若干行。 */
export function SkeletonDetail() {
  return (
    <div className="skeleton-detail" aria-busy="true" aria-label="加载中">
      <SkeletonLine width="56%" />
      <SkeletonLine width="34%" />
      <div className="skeleton-block">
        <SkeletonLine width="100%" />
        <SkeletonLine width="96%" />
        <SkeletonLine width="88%" />
        <SkeletonLine width="70%" />
      </div>
    </div>
  );
}

/** 通知/流水这类纯行列表的骨架。 */
export function SkeletonRows({ rows = 5 }: { rows?: number }) {
  return (
    <ul className="plain" aria-busy="true" aria-label="加载中">
      {Array.from({ length: rows }, (_, i) => (
        <li key={i} className="skeleton-row">
          <SkeletonLine width={i % 3 === 0 ? '58%' : '74%'} />
        </li>
      ))}
    </ul>
  );
}
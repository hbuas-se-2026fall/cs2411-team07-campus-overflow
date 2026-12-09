/**
 * 通用分页器：page 从 1 开始，与后端 PageResult 语义一致。
 * 只负责展示与回调，不持有状态（页码由页面自己管理）。
 */
export function Pager({ page, total, size, onChange, disabled = false }: {
  page: number;
  total: number;
  size: number;
  onChange: (page: number) => void;
  disabled?: boolean;
}) {
  const totalPages = Math.max(1, Math.ceil(total / size));
  if (total === 0) return null;

  return (
    <nav className="pager" aria-label="分页">
      <button disabled={disabled || page <= 1} onClick={() => onChange(page - 1)}>上一页</button>
      <span className="muted">
        第 {page} / {totalPages} 页 · 共 {total} 条
      </span>
      <button disabled={disabled || page >= totalPages} onClick={() => onChange(page + 1)}>下一页</button>
    </nav>
  );
}
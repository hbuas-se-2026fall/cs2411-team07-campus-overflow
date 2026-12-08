import { useMemo, useRef, useState } from 'react';
import { renderMarkdown } from '../markdown';

type Mode = 'edit' | 'split' | 'preview';

/**
 * 带实时预览的 Markdown 编辑器。
 * - 输入即渲染（renderMarkdown 是纯函数，useMemo 缓存，无需防抖也不会卡）
 * - 三个视图：仅编辑 / 左右分栏 / 仅预览；窄屏下 CSS 自动折叠为上下排布
 * - 工具栏直接往选区插入语法，避免用户手敲反引号
 */
export function MarkdownEditor({ value, onChange, rows = 8, placeholder }: {
  value: string;
  onChange: (next: string) => void;
  rows?: number;
  placeholder?: string;
}) {
  const [mode, setMode] = useState<Mode>('split');
  const ref = useRef<HTMLTextAreaElement>(null);
  const html = useMemo(() => renderMarkdown(value), [value]);

  /** 在选区两侧插入标记；没有选中内容时插入占位文字并选中它。 */
  const wrap = (before: string, after: string, fallback: string) => {
    const el = ref.current;
    if (!el) return;
    const start = el.selectionStart;
    const end = el.selectionEnd;
    const selected = value.slice(start, end) || fallback;
    onChange(`${value.slice(0, start)}${before}${selected}${after}${value.slice(end)}`);
    requestAnimationFrame(() => {
      el.focus();
      el.selectionStart = start + before.length;
      el.selectionEnd = start + before.length + selected.length;
    });
  };

  return (
    <div className="md-editor">
      <div className="md-toolbar">
        <div className="md-tools">
          <button type="button" title="加粗" onClick={() => wrap('**', '**', '粗体')}>B</button>
          <button type="button" title="斜体" onClick={() => wrap('*', '*', '斜体')}>I</button>
          <button type="button" title="行内代码" onClick={() => wrap('`', '`', 'code')}>{'<>'}</button>
          <button type="button" title="代码块" onClick={() => wrap('\n```java\n', '\n```\n', '// 代码')}>代码块</button>
          <button type="button" title="引用" onClick={() => wrap('\n> ', '', '引用内容')}>引用</button>
          <button type="button" title="链接" onClick={() => wrap('[', '](https://)', '链接文字')}>链接</button>
        </div>
        <div className="md-modes">
          <button type="button" className={mode === 'edit' ? 'active' : ''} onClick={() => setMode('edit')}>编辑</button>
          <button type="button" className={mode === 'split' ? 'active' : ''} onClick={() => setMode('split')}>分栏</button>
          <button type="button" className={mode === 'preview' ? 'active' : ''} onClick={() => setMode('preview')}>预览</button>
        </div>
      </div>

      <div className={`md-body mode-${mode}`}>
        {mode !== 'preview' && (
          <textarea
            ref={ref}
            rows={rows}
            value={value}
            placeholder={placeholder}
            onChange={(e) => onChange(e.target.value)}
          />
        )}
        {mode !== 'edit' && (
          <div className="md-preview">
            {html
              ? <div dangerouslySetInnerHTML={{ __html: html }} />
              : <p className="muted">预览区：支持标题、列表、引用、粗斜体、代码块（Java/SQL/Shell 高亮）与 @提及。</p>}
          </div>
        )}
      </div>
    </div>
  );
}
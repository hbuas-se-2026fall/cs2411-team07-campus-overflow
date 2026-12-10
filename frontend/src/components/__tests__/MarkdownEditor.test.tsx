import { useState } from 'react';
import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MarkdownEditor } from '../MarkdownEditor';

/** 受控组件的测试外壳：模拟真实页面中 value/onChange 的用法。 */
function Harness({ initial = '', onChange }: { initial?: string; onChange?: (v: string) => void }) {
  const [v, setV] = useState(initial);
  return (
    <MarkdownEditor
      value={v}
      onChange={(next) => {
        setV(next);
        onChange?.(next);
      }}
    />
  );
}

describe('MarkdownEditor 实时预览编辑器', () => {
  it('默认分栏模式同时显示输入框与预览区', () => {
    const { container } = render(<Harness />);
    expect(container.querySelector('textarea')).toBeInTheDocument();
    expect(container.querySelector('.md-preview')).toBeInTheDocument();
  });

  it('输入内容后预览区实时渲染 Markdown', async () => {
    const user = userEvent.setup();
    const { container } = render(<Harness />);
    await user.type(container.querySelector('textarea')!, '**加粗**');
    expect(container.querySelector('.md-preview strong')).toHaveTextContent('加粗');
  });

  it('切换到「编辑」只显示输入框，切换到「预览」只显示预览区', async () => {
    const user = userEvent.setup();
    const { container } = render(<Harness initial="内容" />);

    await user.click(screen.getByRole('button', { name: '编辑' }));
    expect(container.querySelector('textarea')).toBeInTheDocument();
    expect(container.querySelector('.md-preview')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: '预览' }));
    expect(container.querySelector('textarea')).not.toBeInTheDocument();
    expect(container.querySelector('.md-preview')).toBeInTheDocument();
  });

  it('点击加粗按钮在无选中内容时插入占位文字并触发 onChange', async () => {
    const user = userEvent.setup();
    const onChange = vi.fn();
    render(<Harness onChange={onChange} />);

    await user.click(screen.getByRole('button', { name: 'B' }));
    expect(onChange).toHaveBeenLastCalledWith('**粗体**');
  });

  it('输入为空时预览区显示用法提示', () => {
    const { container } = render(<Harness />);
    expect(container.querySelector('.md-preview')).toHaveTextContent('支持标题、列表、引用');
  });
});

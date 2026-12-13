import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Pager } from '../Pager';

describe('Pager 分页器', () => {
  it('总数为 0 时不渲染任何内容', () => {
    const { container } = render(<Pager page={1} total={0} size={10} onChange={() => {}} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('按 total/size 向上取整计算总页数并显示条目数', () => {
    render(<Pager page={2} total={25} size={10} onChange={() => {}} />);
    expect(screen.getByText('第 2 / 3 页 · 共 25 条')).toBeInTheDocument();
  });

  it('第一页禁用上一页，最后一页禁用下一页', () => {
    const { rerender } = render(<Pager page={1} total={25} size={10} onChange={() => {}} />);
    expect(screen.getByRole('button', { name: '上一页' })).toBeDisabled();
    expect(screen.getByRole('button', { name: '下一页' })).toBeEnabled();

    rerender(<Pager page={3} total={25} size={10} onChange={() => {}} />);
    expect(screen.getByRole('button', { name: '上一页' })).toBeEnabled();
    expect(screen.getByRole('button', { name: '下一页' })).toBeDisabled();
  });

  it('点击下一页与上一页时回传正确页码', async () => {
    const onChange = vi.fn();
    const user = userEvent.setup();
    render(<Pager page={2} total={25} size={10} onChange={onChange} />);

    await user.click(screen.getByRole('button', { name: '下一页' }));
    expect(onChange).toHaveBeenLastCalledWith(3);

    await user.click(screen.getByRole('button', { name: '上一页' }));
    expect(onChange).toHaveBeenLastCalledWith(1);
  });

  it('disabled 为真时两个按钮都不可点击', () => {
    render(<Pager page={2} total={25} size={10} onChange={() => {}} disabled />);
    expect(screen.getByRole('button', { name: '上一页' })).toBeDisabled();
    expect(screen.getByRole('button', { name: '下一页' })).toBeDisabled();
  });
});

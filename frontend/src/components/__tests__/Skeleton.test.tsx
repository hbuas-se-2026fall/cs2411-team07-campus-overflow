import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { SkeletonDetail, SkeletonLine, SkeletonList, SkeletonRows } from '../Skeleton';

describe('Skeleton 骨架屏', () => {
  it('SkeletonLine 按传入宽度渲染', () => {
    const { container } = render(<SkeletonLine width="60%" />);
    const el = container.querySelector('.skeleton-line') as HTMLElement;
    expect(el).toBeInTheDocument();
    expect(el.style.width).toBe('60%');
  });

  it('SkeletonList 渲染指定行数并标记 aria-busy', () => {
    const { container } = render(<SkeletonList rows={3} />);
    expect(container.querySelectorAll('.skeleton-card')).toHaveLength(3);
    expect(screen.getByLabelText('加载中')).toHaveAttribute('aria-busy', 'true');
  });

  it('SkeletonDetail 渲染标题与正文占位块', () => {
    const { container } = render(<SkeletonDetail />);
    expect(container.querySelector('.skeleton-detail')).toBeInTheDocument();
    expect(container.querySelector('.skeleton-block')).toBeInTheDocument();
  });

  it('SkeletonRows 默认渲染 5 行', () => {
    const { container } = render(<SkeletonRows />);
    expect(container.querySelectorAll('.skeleton-row')).toHaveLength(5);
  });
});

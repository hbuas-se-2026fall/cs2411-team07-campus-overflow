import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * 统一的数据加载 hook：loading / error / retry 三件套。
 *
 * 用递增序号防止"快速切换筛选条件时旧请求覆盖新结果"
 * （典型场景：用户连续点两个标签，先发的请求后返回）。
 */
export function useAsyncData<T>(loader: () => Promise<T>, deps: unknown[]) {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const seq = useRef(0);

  useEffect(() => {
    const current = ++seq.current;
    let alive = true;
    setLoading(true);
    loader()
      .then((result) => {
        if (!alive || current !== seq.current) return;
        setData(result);
        setError('');
      })
      .catch((e: unknown) => {
        if (!alive || current !== seq.current) return;
        setError(e instanceof Error ? e.message : '加载失败，请重试');
      })
      .finally(() => {
        if (!alive || current !== seq.current) return;
        setLoading(false);
      });
    return () => { alive = false; };
    // loader 每次渲染都会变，故意不放进依赖；由调用方通过 deps 精确控制重载时机
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, attempt]);

  /** 重新拉取（错误重试按钮、操作成功后的刷新都用它）。 */
  const reload = useCallback(() => setAttempt((n) => n + 1), []);

  return { data, loading, error, reload, setData };
}
import { expect, test, type Page } from '@playwright/test';

/** 与后端 QuestionSummary 字段一致的确定性数据。 */
const author = { id: 11, displayName: '陈雨洁', role: 'STUDENT', verified: false };
const items = [
  { id: 1, title: '如何理解 Spring 事务传播？', excerpt: 'REQUIRED 与 REQUIRES_NEW 的区别', tags: ['java', 'spring'], author, score: 5, answerCount: 2, viewCount: 30, accepted: false, createdAt: '2026-12-01T10:00:00' },
  { id: 2, title: 'MySQL 全文检索中文分词怎么做？', excerpt: 'ngram parser 的配置方式', tags: ['mysql'], author, score: 3, answerCount: 0, viewCount: 12, accepted: false, createdAt: '2026-12-02T09:30:00' },
  { id: 3, title: 'Redis 缓存穿透怎么处理？', excerpt: '布隆过滤器与空值缓存', tags: ['redis'], author, score: 8, answerCount: 4, viewCount: 66, accepted: true, createdAt: '2026-12-03T14:15:00' },
];

const me = { id: 7, username: '2023001', displayName: '陈雨洁', role: 'STUDENT' };

/** 统一拦截 /api：未匹配的请求一律返回空对象，避免用例受未 mock 接口影响。 */
async function mockApi(page: Page, overrides: Record<string, unknown> = {}) {
  await page.route('**/api/v1/**', async (route) => {
    const url = new URL(route.request().url());
    const path = url.pathname;

    if (path.endsWith('/auth/csrf')) return route.fulfill({ json: { token: 'test-token' } });
    if (path.endsWith('/tags/popular')) return route.fulfill({ json: [] });
    if (path.endsWith('/notifications/unread-count')) return route.fulfill({ json: { count: 0 } });

    for (const [suffix, payload] of Object.entries(overrides)) {
      if (path.endsWith(suffix)) {
        if (typeof payload === 'function') return (payload as (r: typeof route) => Promise<void>)(route);
        return route.fulfill({ json: payload });
      }
    }

    if (path.endsWith('/questions')) {
      const n = Number(url.searchParams.get('page') ?? '1');
      return route.fulfill({ json: { items, total: 25, page: n, size: 10 } });
    }
    return route.fulfill({ json: {} });
  });
}

test('旅程 1：游客浏览问题列表并翻页', async ({ page }) => {
  const requestedPages: string[] = [];
  await mockApi(page, {
    '/auth/me': (route) => route.fulfill({ status: 401, json: { code: 'AUTH-401', detail: '未登录' } }),
    '/questions': (route) => {
      const n = new URL(route.request().url()).searchParams.get('page') ?? '1';
      requestedPages.push(n);
      return route.fulfill({ json: { items, total: 25, page: Number(n), size: 10 } });
    },
  });

  await page.goto('/');

  await expect(page.getByText('全部问题 · 共 25 条')).toBeVisible();
  await expect(page.locator('.qtitle')).toHaveCount(3);
  await expect(page.getByText('第 1 / 3 页 · 共 25 条')).toBeVisible();

  await page.getByRole('button', { name: '下一页' }).click();

  await expect(page.getByText('第 2 / 3 页 · 共 25 条')).toBeVisible();
  await expect(page.getByRole('button', { name: '上一页' })).toBeEnabled();
  expect(requestedPages).toContain('2');
});

test('旅程 2：登录失败时展示后端返回的错误信息', async ({ page }) => {
  await mockApi(page, {
    '/auth/me': (route) => route.fulfill({ status: 401, json: { code: 'AUTH-401', detail: '未登录' } }),
    '/auth/login': (route) =>
      route.fulfill({ status: 401, json: { code: 'AUTH-002', detail: '用户名或密码错误' } }),
  });

  await page.goto('/login');
  await page.locator('button.primary').click();

  await expect(page.locator('p.error')).toHaveText('用户名或密码错误');
});

test('旅程 3：登录成功后跳转首页并显示用户昵称', async ({ page }) => {
  await mockApi(page, {
    '/auth/me': (route) => route.fulfill({ status: 401, json: { code: 'AUTH-401', detail: '未登录' } }),
    '/auth/login': (route) => route.fulfill({ json: me }),
    '/questions': (route) => route.fulfill({ json: { items: [], total: 0, page: 1, size: 10 } }),
  });

  await page.goto('/login');
  await page.getByLabel('学号 / 工号').fill('2023001');
  await page.getByLabel('密码').fill('Campus2026');
  await page.locator('button.primary').click();

  await expect(page).toHaveURL('http://localhost:5173/');
  await expect(page.locator('.user span').first()).toHaveText('陈雨洁');
  await expect(page.getByText('全部问题 · 共 0 条')).toBeVisible();
});

test('旅程 4：未登录访问提问页被重定向到登录页', async ({ page }) => {
  await mockApi(page, {
    '/auth/me': (route) => route.fulfill({ status: 401, json: { code: 'AUTH-401', detail: '未登录' } }),
  });

  await page.goto('/ask');

  await expect(page).toHaveURL('http://localhost:5173/login');
  await expect(page.locator('button.primary')).toBeVisible();
});

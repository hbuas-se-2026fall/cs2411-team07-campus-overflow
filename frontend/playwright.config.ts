import { defineConfig } from '@playwright/test';

/**
 * 端到端测试配置。
 * 后端不参与：所有 /api 请求由用例内 route 拦截并返回确定性数据，
 * 因此无需 MySQL / Redis / Docker，任何机器都能一键复现。
 */
export default defineConfig({
  testDir: './e2e',
  timeout: 30_000,
  fullyParallel: false,
  workers: 1,
  reporter: [['list']],
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'off',
    screenshot: 'only-on-failure',
  },
  webServer: {
    command: 'npm run dev',
    url: 'http://localhost:5173',
    reuseExistingServer: true,
    timeout: 90_000,
  },
});

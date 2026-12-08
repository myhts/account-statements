// The client's journey in a real browser, against the real service and screen.
//
// Before the first run, once:
//   npm --prefix ../web ci              the screen's dependencies, for the Vite dev server
//   npm ci && npx playwright install chromium
//
// Every run starts both servers itself and never reuses a running one, so the data is the seed.
// Ports 8080 and 5173 must be free.
import { defineConfig, devices } from '@playwright/test'

export default defineConfig({
  testDir: '.',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  timeout: 60_000,
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      // The service, with its in-memory database and the seed.
      command: './mvnw -q spring-boot:run',
      cwd: '..',
      url: 'http://localhost:8080/api/accounts',
      timeout: 180_000,
      reuseExistingServer: false,
      gracefulShutdown: { signal: 'SIGTERM', timeout: 5000 },
    },
    {
      // The screen; its dev server sends /api on to the service.
      command: 'npm run dev -- --port 5173 --strictPort',
      cwd: '../web',
      url: 'http://localhost:5173',
      timeout: 60_000,
      reuseExistingServer: false,
    },
  ],
})

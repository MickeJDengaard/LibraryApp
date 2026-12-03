import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  testDir: './e2eTests',

  use: {
    /* Base URL to use in actions like `await page.goto('/')`. */
    baseURL: 'http://localhost:8080',

    /* Collect trace when retrying the failed test. See https://playwright.dev/docs/trace-viewer */
    trace: 'on-first-retry',
  },

  projects: [
    // 1. Runs first: signs up and logs in all test users.
    //    When every test is done, the 'teardown' project runs (also if tests fail).
    { name: 'setup', testMatch: /.*\.setup\.ts/, teardown: 'teardown' },

    // 3. Runs last: deletes the test users (auth.teardown.ts).
    { name: 'teardown', testMatch: /.*\.teardown\.ts/ },

    // 2. The tests. Each browser uses only its own users.
    //    Default user is the lender. A test that needs the reserver opens
    //    browser.newContext({ storageState: 'playwright/.auth/<browser>-reserver.json' }).
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        storageState: 'playwright/.auth/chromium-lender.json',
      },
      dependencies: ['setup'],
    },

    {
      name: 'firefox',
      use: {
        ...devices['Desktop Firefox'],
        storageState: 'playwright/.auth/firefox-lender.json',
      },
      dependencies: ['setup'],
    },

    {
      name: 'webkit',
      use: {
        ...devices['Desktop Safari'],
        storageState: 'playwright/.auth/webkit-lender.json',
      },
      dependencies: ['setup'],
    },

    {
      name: 'msedge',
      use: {
        ...devices['Desktop Edge'],
        channel: 'msedge', // the real Microsoft Edge, install with: npx playwright install msedge
        storageState: 'playwright/.auth/msedge-lender.json',
      },
      dependencies: ['setup'],
    },
  ],
});

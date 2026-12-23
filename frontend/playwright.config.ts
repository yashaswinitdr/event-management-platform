import { defineConfig, devices } from '@playwright/test'

/** Needs the whole project running: docker compose up -d --build --wait */
export default defineConfig({
  testDir: 'e2e',
  fullyParallel: true,
  forbidOnly: Boolean(process.env.CI),
  workers: 2,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: process.env.BASE_URL ?? 'http://localhost:3000',
    // On your computer the tests use the Chrome you already have. GitHub Actions installs its own Chromium.
    channel: process.env.CI ? undefined : 'chrome',
    trace: 'retain-on-failure',
    // The website must not depend on the time zone of the visitor.
    timezoneId: 'Asia/Tokyo',
  },
  projects: [
    { name: 'desktop', use: devices['Desktop Chrome'] },
    { name: 'phone', use: devices['Pixel 7'], grep: /@phone/ },
  ],
})

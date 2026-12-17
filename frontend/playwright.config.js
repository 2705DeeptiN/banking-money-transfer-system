import { defineConfig } from '@playwright/test'
import process from 'node:process'

export default defineConfig({
  testDir: './e2e',
  workers: 1,
  timeout: 90000,
  expect: { timeout: 12000 },
  use: {
    baseURL: 'http://localhost:5173',
    channel: process.env.BROWSER_CHANNEL || 'chrome',
    viewport: { width: 1440, height: 960 },
    reducedMotion: 'reduce',
  },
  webServer: [
    {
      command: 'java -Xmx256m -jar target/banking-api-0.0.1-SNAPSHOT.jar --server.address=127.0.0.1',
      cwd: '../backend',
      url: 'http://127.0.0.1:8080/actuator/health',
      timeout: 120000,
      reuseExistingServer: true,
    },
    { command: 'npm run dev', url: 'http://localhost:5173', reuseExistingServer: true },
  ],
})

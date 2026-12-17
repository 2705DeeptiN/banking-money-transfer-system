import { test, expect } from '@playwright/test'
import { randomUUID } from 'node:crypto'

test('registration and protected routing', async ({ page }) => {
  await page.goto('/')
  await expect(page).toHaveURL(/login$/)
  await page.getByRole('link', { name: 'Register' }).click()
  await page.getByLabel('Full name').fill('Mira Shah')
  await page.getByLabel('Email address').fill(randomUUID() + '@example.com')
  const secret = randomUUID()
  await page.locator('[name=password]').fill(secret)
  await page.getByLabel('Confirm password').fill(secret)
  await page.getByRole('button', { name: 'Register' }).click()
  await expect(page).toHaveURL('http://localhost:5173/')
  await page.reload()
  await expect(page).toHaveURL(/login$/)
})

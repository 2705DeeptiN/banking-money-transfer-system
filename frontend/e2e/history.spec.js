import { test, expect } from '@playwright/test'
import { randomUUID } from 'node:crypto'

test('keyboard navigation, pagination and a cross-user debit', async ({ page, request }) => {
  const base = 'http://127.0.0.1:8080/api/v1'
  async function customer(fullName) {
    const credentials = { email: randomUUID() + '@example.com', password: randomUUID() }
    const registration = await request.post(base + '/auth/register', { data: { fullName, ...credentials } })
    expect(registration.status()).toBe(201)
    const session = await request.post(base + '/auth/login', { data: credentials })
    const headers = { Authorization: 'Bearer ' + (await session.json()).accessToken }
    const account = await request.post(base + '/accounts', {
      headers, data: { accountName: 'Savings', initialBalance: '100.00' },
    })
    expect(account.status()).toBe(201)
    return { credentials, headers, account: await account.json() }
  }
  const sender = await customer('Test Sender')
  const recipient = await customer('Test Receiver')
  for (let index = 1; index <= 10; index++) {
    const result = await request.post(base + '/transfers', {
      headers: { ...sender.headers, 'Idempotency-Key': randomUUID() },
      data: {
        sourceAccountId: sender.account.id,
        destinationAccountNumber: recipient.account.accountNumber,
        amount: '1.25',
        description: 'Payment ' + index,
      },
    })
    expect(result.status()).toBe(201)
  }
  await page.goto('/login')
  await page.getByLabel('Email address').fill(sender.credentials.email)
  await page.locator('[name=password]').fill(sender.credentials.password)
  await page.locator('[name=password]').press('Enter')
  const history = page.getByRole('navigation').getByText('History')
  await history.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByText('Payment 10', { exact: true })).toBeVisible()
  await expect(page.getByText('Debit', { exact: true })).toHaveCount(10)
  await page.getByRole('button', { name: 'Next' }).press('Enter')
  await expect(page.getByText('Opening balance')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Next' })).toBeDisabled()
  await page.getByRole('button', { name: 'Previous' }).press('Enter')
  await expect(page.getByText('Payment 10', { exact: true })).toBeVisible()
})

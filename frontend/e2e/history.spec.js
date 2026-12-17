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
  const outsider = await customer('Test Observer')
  const key = randomUUID()
  async function send(amount, destinationAccountNumber, id = randomUUID()) {
    return request.post(base + '/transfers', {
      headers: { ...sender.headers, 'Idempotency-Key': id },
      data: { sourceAccountId: sender.account.id, destinationAccountNumber, amount },
    })
  }
  const number = recipient.account.accountNumber
  const first = await send('12.34', number, key)
  expect(first.status()).toBe(201)
  const receipt = await first.json()
  const replay = await send('12.34', number, key)
  expect(replay.status()).toBe(201)
  expect(await replay.json()).toEqual(receipt)
  expect((await send('12.35', number, key)).status()).toBe(409)
  expect((await send('87.67', number)).status()).toBe(422)
  expect((await send('1.00', '000000000000')).status()).toBe(404)

  const receiptPath = '/transactions/' + receipt.referenceNumber
  for (const [user, balance, direction] of [
    [sender, '87.66', 'DEBIT'],
    [recipient, '112.34', 'CREDIT'],
  ]) {
    const headers = user.headers
    const path = '/accounts/' + user.account.id
    const detail = await request.get(base + path, { headers })
    expect((await detail.json()).balance).toBe(balance)
    const shared = await request.get(base + receiptPath, { headers })
    expect(shared.status()).toBe(200)
    const entry = await shared.json()
    expect(entry).toMatchObject({ direction, amount: '12.34', referenceNumber: receipt.referenceNumber })
    for (const route of ['/transactions', path + '/transactions']) {
      const history = await request.get(base + route, { headers })
      const result = await history.json()
      expect(result.totalElements).toBe(2)
      expect(result.content[0]).toEqual(entry)
    }
    for (const route of [path, path + '/transactions', receiptPath]) {
      const denied = await request.get(base + route, { headers: outsider.headers })
      expect(denied.status()).toBe(404)
    }
  }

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
  for (const width of [320, 390]) {
    await page.setViewportSize({ width, height: 620 })
    await page.keyboard.press('End')
    const last = page.locator('.activityRow').last()
    await expect(last).toBeInViewport({ ratio: 1 })
    const row = await last.boundingBox()
    const nav = await page.getByRole('navigation').boundingBox()
    expect(row.y + row.height).toBeLessThanOrEqual(nav.y)
    await last.click({ trial: true })
  }
  await page.getByRole('button', { name: 'Next' }).press('Enter')
  await expect(page.getByText('Opening balance')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Next' })).toBeDisabled()
  await page.getByRole('button', { name: 'Previous' }).press('Enter')
  await expect(page.getByText('Payment 10', { exact: true })).toBeVisible()
})

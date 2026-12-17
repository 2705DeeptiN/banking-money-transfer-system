import test from 'node:test'
import assert from 'node:assert/strict'
import { amountError, money } from '../src/utils/format.js'
import { transferAttempt } from '../src/api/client.js'

test('money remains exact beyond safe integers and uses INR grouping', () => {
  assert.equal(money('100000000000000000.01'), '₹1,00,00,00,00,00,00,00,000.01')
  assert.equal(money('001.5'), '₹1.50')
})

test('opening balances permit zero, transfers require positive decimal strings', () => {
  assert.equal(amountError('0.00', true), '')
  for (const value of ['0', '0.00', '-1', '1.000', '1e3', '123456789012345678'])
    assert.ok(amountError(value))
  assert.equal(amountError('0.01'), '')
})

test('retry snapshot is immutable and preserves leading zeros', () => {
  const body = { destinationAccountNumber: '001234567890', amount: '1.00' }
  const attempt = transferAttempt(body)
  body.amount = '2.00'
  assert.equal(attempt.body.amount, '1.00')
  assert.equal(attempt.body.destinationAccountNumber, '001234567890')
  assert.notEqual(transferAttempt(body).key, attempt.key)
  assert.ok(Object.isFrozen(attempt.body))
})

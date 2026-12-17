import { apiBaseUrl } from './config.js'

const messages = {
  TOO_MANY_REQUESTS: 'Too many attempts. Wait a minute and try again.',
  INVALID_CREDENTIALS: 'Incorrect email or password.',
  RECIPIENT_NOT_FOUND: 'No account matches that recipient number.',
  ACCOUNT_NOT_FOUND: 'This account is unavailable.',
  TRANSACTION_NOT_FOUND: 'This receipt is unavailable.',
  INSUFFICIENT_FUNDS: 'Insufficient funds. Enter an amount within your available balance.',
  BALANCE_LIMIT_EXCEEDED: 'This amount would exceed the recipient’s balance limit.',
  IDEMPOTENCY_CONFLICT:
    'This request conflicts with an earlier transfer. Check your history before continuing.',
  SELF_TRANSFER: 'Choose a different recipient account.',
  EMAIL_ALREADY_EXISTS: 'That email is already registered. Sign in instead.',
}

export async function request(path, { token, body, key, signal } = {}) {
  const headers = { Accept: 'application/json' }
  if (token) headers.Authorization = 'Bearer ' + token
  if (body) headers['Content-Type'] = 'application/json'
  if (key) headers['Idempotency-Key'] = key
  const timeout = AbortSignal.timeout(20000)
  let response, data
  try {
    response = await fetch(apiBaseUrl + path, {
      method: body ? 'POST' : 'GET',
      headers,
      body: body && JSON.stringify(body),
      signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
      cache: 'no-store',
      credentials: 'omit',
    })
    data = await response.json()
  } catch {
    throw Object.assign(new Error('Could not confirm the server response. Check your connection.'), {
      uncertain: true,
    })
  }
  if (response.ok) return data
  const status = response.status
  const message =
    messages[data.code] ||
    (status >= 500
      ? 'The service is temporarily unavailable.'
      : Object.values(data.fieldErrors || {})[0] || data.message || 'Please check your request.')
  throw Object.assign(new Error(message), { status, uncertain: status >= 500 })
}

export function transferAttempt(payload) {
  return Object.freeze({ key: crypto.randomUUID(), body: Object.freeze({ ...payload }) })
}

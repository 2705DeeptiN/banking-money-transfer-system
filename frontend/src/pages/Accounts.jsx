import { useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { ArrowUpRight, Check, Copy, Landmark, Plus, Send, Wallet, PiggyBank } from 'lucide-react'
import { useSession } from '../context/session'
import { amountError, money, dateLabel } from '../utils/format'
import { Alert, Back, Load } from '../components/UI'
import { Activity } from './History'

export function CopyNumber({ number }) {
  const [status, set] = useState('')
  async function copy() {
    try {
      await navigator.clipboard.writeText(number)
      set('Copied')
    } catch {
      set('Select the number to copy')
    }
    setTimeout(() => set(''), 2500)
  }
  return (
    <div className="flex items-center gap-2 text-[14px] tabular-nums muted">
      <span className="select-all">{number}</span>
      <button className="copy" aria-label={'Copy account number ' + number} onClick={copy}>
        {status === 'Copied' ? <Check size={15} /> : <Copy size={15} />}
      </button>
      <span role="status" className="text-xs">
        {status}
      </span>
    </div>
  )
}

export function AccountCards({ accounts }) {
  if (!accounts.length)
    return (
      <div className="panel empty">
        <Landmark />
        <h3>No accounts yet</h3>
        <p>Create an account to start using simulated funds.</p>
      </div>
    )
  return (
    <div className="cards">
      {accounts.map((account, i) => {
        const Icon = [Wallet, PiggyBank, Landmark][i % 3]
        return (
          <article className="panel account" key={account.id}>
            <div className="flex items-center gap-3">
              <span className={'tile tone' + (i % 3)}>
                <Icon size={22} />
              </span>
              <div className="flex-1 min-w-0">
                <h3>
                  <Link to={'/accounts/' + account.id}>{account.accountName}</Link>
                </h3>
                <CopyNumber number={account.accountNumber} />
              </div>
              <ArrowUpRight size={19} className="muted" />
            </div>
            <div className="value">{money(account.balance)}</div>
          </article>
        )
      })}
    </div>
  )
}

export function Accounts() {
  return (
    <>
      <div className="heading">
        <h1>Accounts</h1>
        <Link to="/accounts/new" className="btn">
          <Plus size={18} />
          Create account
        </Link>
      </div>
      <Load path="/accounts">
        {(data) => (
          <>
            <p className="muted mb-5">
              {data.accounts.length} accounts · {money(data.totalBalance)} available
            </p>
            <AccountCards accounts={data.accounts} />
          </>
        )}
      </Load>
    </>
  )
}

export function CreateAccount() {
  const { api, refresh } = useSession()
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function submit(event) {
    event.preventDefault()
    if (busy) return
    const { accountName, initialBalance } = Object.fromEntries(new FormData(event.currentTarget))
    if (!accountName.trim()) return setError('Enter an account name.')
    const issue = amountError(initialBalance, true)
    if (issue) return setError(issue)
    setBusy(true)
    try {
      const result = await api('/accounts', {
        body: { accountName: accountName.trim(), initialBalance },
      })
      refresh()
      navigate('/accounts/' + result.id, { replace: true, state: { created: true } })
    } catch (err) {
      setError(
        err.uncertain ? 'Check Accounts before trying again. Creation may have succeeded.' : err.message,
      )
      setBusy(false)
    }
  }
  return (
    <div className="narrow">
      <Back to="/accounts">Accounts</Back>
      <h1>Create account</h1>
      <form onSubmit={submit} className="panel sheet fields">
        <label>
          Account name
          <input name="accountName" required maxLength={60} placeholder="e.g. Everyday savings" />
        </label>
        <label>
          Initial balance (₹)
          <input name="initialBalance" required inputMode="decimal" placeholder="0.00" />
        </label>
        <p className="muted text-sm">Use simulated INR only. You can start with ₹0.00.</p>
        <Alert>{error}</Alert>
        <button className="btn" disabled={busy}>
          {busy ? 'Creating…' : 'Create account'}
        </button>
      </form>
    </div>
  )
}

export function AccountDetails() {
  const { id } = useParams()
  const location = useLocation()
  return (
    <>
      <Back to="/accounts">Accounts</Back>
      {location.state?.created && (
        <p role="status" className="success mb-5">
          Account created successfully.
        </p>
      )}
      <Load path={'/accounts/' + id}>
        {(account) => (
          <>
            <div className="panel sheet flex justify-between flex-wrap gap-6 items-center">
              <div>
                <h1>{account.accountName}</h1>
                <CopyNumber number={account.accountNumber} />
                <div className="value">{money(account.balance)}</div>
                <p className="muted text-sm">Opened {dateLabel(account.createdAt)} · INR</p>
              </div>
              <Link to={'/transfer?from=' + id} className="btn">
                <Send size={18} />
                Transfer money
              </Link>
            </div>
            <h2 className="mt-8 mb-4">Account activity</h2>
            <Activity accountId={id} />
          </>
        )}
      </Load>
    </>
  )
}

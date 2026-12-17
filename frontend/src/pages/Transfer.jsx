import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ArrowRight, ShieldCheck, Send } from 'lucide-react'
import { useSession } from '../context/session'
import { money, amountError } from '../utils/format'
import { transferAttempt } from '../api/client'
import { Alert, Load } from '../components/UI'
import { ReceiptDetails } from './History'

function Form({ accounts }) {
  const [params] = useSearchParams()
  const { pending, setPending, submitTransfer } = useSession()
  const attempt = pending?.attempt
  const previous = attempt?.body
  const [sourceId, choose] = useState(String(previous?.sourceAccountId || params.get('from') || ''))
  const [initial, setInitial] = useState(previous)
  const [error, setError] = useState('')
  const source = accounts.find((a) => String(a.id) === sourceId) || accounts[0]

  if (!source)
    return (
      <div className="panel sheet empty">
        <h2>Open your first account</h2>
        <p>You need an account before sending money.</p>
        <Link className="btn" to="/accounts/new">
          Create account
        </Link>
      </div>
    )

  function review(event) {
    event.preventDefault()
    const { recipient, amount, description } = Object.fromEntries(new FormData(event.currentTarget))
    if (source.accountNumber === recipient) return setError('Choose a different destination account.')
    const issue = amountError(amount)
    if (issue) return setError(issue)
    setError('')
    setPending({
      attempt: transferAttempt({
        sourceAccountId: source.id,
        destinationAccountNumber: recipient,
        amount,
        description: description.trim() || null,
      }),
    })
  }

  function edit() {
    setInitial(previous)
    choose(String(previous.sourceAccountId))
    setPending(null)
  }

  if (attempt)
    return (
      <section className="panel sheet fields">
        <h2>Review transfer</h2>
        <div>
          <p className="muted">You’re sending</p>
          <div className="value">{money(previous.amount)}</div>
        </div>
        <dl>
          <dt>From</dt>
          <dd>
            {source.accountName}
            <br />
            {source.accountNumber}
          </dd>
          <dt>To account</dt>
          <dd>{previous.destinationAccountNumber}</dd>
          {previous.description && (
            <>
              <dt>Description</dt>
              <dd>{previous.description}</dd>
            </>
          )}
        </dl>
        <Alert>
          {pending.uncertain
            ? 'Transfer not confirmed. Retry this same request to check the result safely. Do not start a second transfer.'
            : pending.message}
        </Alert>
        <div className="actions">
          {!pending.uncertain && (
            <button className="btn secondary" disabled={pending.sending} onClick={edit}>
              Edit details
            </button>
          )}
          {(!pending.message || pending.uncertain) && (
            <button
              className="btn flex-1"
              disabled={pending.sending}
              onClick={() => submitTransfer(attempt)}
            >
              <Send size={17} />
              {pending.sending ? 'Sending…' : pending.uncertain ? 'Retry transfer' : 'Confirm transfer'}
            </button>
          )}
        </div>
      </section>
    )

  return (
    <form onSubmit={review} className="panel sheet fields">
      <label>
        From account
        <select value={source.id} onChange={(event) => choose(event.target.value)}>
          {accounts.map((account) => (
            <option key={account.id} value={account.id}>
              {account.accountName} · {account.accountNumber}
            </option>
          ))}
        </select>
        <span className="block mt-2 text-emerald-800 text-sm">Available: {money(source.balance)}</span>
      </label>
      <label>
        Recipient account number
        <input
          name="recipient"
          inputMode="numeric"
          pattern="[0-9]{12}"
          required
          maxLength={12}
          title="Enter a 12-digit account number"
          placeholder="12-digit account number"
          defaultValue={initial?.destinationAccountNumber}
        />
      </label>
      <label>
        Amount (₹)
        <input
          name="amount"
          inputMode="decimal"
          required
          placeholder="0.00"
          defaultValue={initial?.amount}
        />
      </label>
      <label>
        Description <span className="muted font-normal">(optional)</span>
        <input
          name="description"
          maxLength={255}
          placeholder="What’s this for?"
          defaultValue={initial?.description || ''}
        />
      </label>
      <Alert>{error}</Alert>
      <button className="btn">
        Review transfer
        <ArrowRight size={17} />
      </button>
      <p className="muted text-sm flex gap-2 items-center">
        <ShieldCheck size={16} />
        Only simulated funds will move.
      </p>
    </form>
  )
}

export default function Transfer() {
  const { pending, setPending } = useSession()
  return (
    <div className="narrow">
      <h1>{pending?.receipt ? 'Transfer receipt' : 'Transfer money'}</h1>
      {pending?.receipt ? (
        <>
          <ReceiptDetails item={pending.receipt} />
          <div className="actions mt-5">
            <Link to="/" className="btn flex-1" onClick={() => setPending(null)}>
              Back to dashboard
            </Link>
            <button className="btn secondary" onClick={() => setPending(null)}>
              New transfer
            </button>
          </div>
        </>
      ) : (
        <Load path="/accounts">{(data) => <Form accounts={data.accounts} />}</Load>
      )}
    </div>
  )
}

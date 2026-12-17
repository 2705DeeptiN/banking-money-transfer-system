import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom'
import {
  ArrowDownLeft,
  ArrowUpRight,
  ArrowLeftRight,
  ChevronLeft,
  ChevronRight,
  History as Clock,
  Check,
} from 'lucide-react'
import { money, dateLabel } from '../utils/format'
import { Back, Load } from '../components/UI'

const kinds = {
  CREDIT: [ArrowDownLeft, 'Credit', '+'],
  DEBIT: [ArrowUpRight, 'Debit', '−'],
  INTERNAL: [ArrowLeftRight, 'Internal', ''],
}

function Row({ item }) {
  const { pathname, search } = useLocation()
  const [Icon, label, sign] = kinds[item.direction]
  const title =
    item.type === 'OPENING_BALANCE'
      ? 'Opening balance'
      : item.description ||
        (item.direction === 'INTERNAL'
          ? 'Between accounts'
          : item.direction === 'CREDIT'
            ? 'Transfer received'
            : 'Transfer sent')
  return (
    <Link
      className={'activityRow ' + item.direction}
      to={'/history/' + item.referenceNumber}
      state={{ back: pathname + search }}
    >
      <span className="tile">
        <Icon size={19} />
      </span>
      <div className="min-w-0">
        <strong className="block truncate">{title}</strong>
        <div className="muted text-xs mt-1">Ref. {item.referenceNumber.slice(0, 8)}</div>
      </div>
      <span className="when muted">{dateLabel(item.createdAt)}</span>
      <span className="kind">{label}</span>
      <strong className="figure">
        {sign}
        {money(item.amount)}
      </strong>
      <ChevronRight size={16} className="muted chevron" />
    </Link>
  )
}

export function Activity({ accountId, recent = false }) {
  const [params, set] = useSearchParams()
  const page = recent ? 0 : Math.max(0, Number.parseInt(params.get('page'), 10) || 0)
  const path =
    (accountId ? '/accounts/' + accountId : '') +
    '/transactions?page=' +
    page +
    '&size=' +
    (recent ? 5 : 10)
  function go(next) {
    const query = new URLSearchParams(params)
    query.set('page', next)
    set(query)
  }
  return (
    <Load path={path}>
      {(data) => (
        <div className="panel activity" aria-label="Transactions" role="region">
          {data.content.length ? (
            data.content.map((item) => <Row key={item.referenceNumber} item={item} />)
          ) : (
            <div className="empty">
              <Clock />
              <h3>{page ? 'No more transactions' : 'No transactions yet'}</h3>
            </div>
          )}
          {!recent && (page > 0 || data.totalPages > 1) && (
            <div className="pager">
              <button className="btn secondary" disabled={!page} onClick={() => go(page - 1)}>
                <ChevronLeft size={16} />
                Previous
              </button>
              <span>
                {page + 1} / {data.totalPages}
              </span>
              <button
                className="btn secondary"
                disabled={page + 1 >= data.totalPages}
                onClick={() => go(page + 1)}
              >
                Next
                <ChevronRight size={16} />
              </button>
            </div>
          )}
        </div>
      )}
    </Load>
  )
}

export function History() {
  const [params, set] = useSearchParams()
  const accountId = params.get('account')
  return (
    <>
      <div className="heading">
        <h1>Transaction history</h1>
        <Load path="/accounts">
          {({ accounts }) => (
            <select
              aria-label="Filter by account"
              className="filter"
              value={accountId || ''}
              onChange={(e) => set(e.target.value ? { account: e.target.value } : {})}
            >
              <option value="">All accounts</option>
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.accountName} · {a.accountNumber.slice(-4)}
                </option>
              ))}
            </select>
          )}
        </Load>
      </div>
      <Activity accountId={accountId} />
    </>
  )
}

export function ReceiptDetails({ item }) {
  const [Icon, label, sign] = item.direction ? kinds[item.direction] : [Check, 'Transfer successful', '']
  return (
    <section className={'panel sheet receipt ' + (item.direction || 'CREDIT')}>
      <div className="text-center">
        <span className="tile mx-auto mb-4">
          <Icon />
        </span>
        <h2>{label}</h2>
        <div className="value">
          {sign}
          {money(item.amount)}
        </div>
        <p className="muted text-sm">{dateLabel(item.createdAt, true)}</p>
      </div>
      <dl>
        <dt>From</dt>
        <dd>{item.sourceAccountNumber || 'Opening balance'}</dd>
        <dt>To</dt>
        <dd>{item.destinationAccountNumber}</dd>
        {item.description && (
          <>
            <dt>Description</dt>
            <dd>{item.description}</dd>
          </>
        )}
        <dt>Reference</dt>
        <dd>{item.referenceNumber}</dd>
      </dl>
    </section>
  )
}

export function Receipt() {
  const { reference } = useParams()
  const { state } = useLocation()
  return (
    <div className="narrow">
      <Back to={state?.back || '/history'}>Back</Back>
      <h1>Transaction receipt</h1>
      <Load path={'/transactions/' + reference}>{(item) => <ReceiptDetails item={item} />}</Load>
    </div>
  )
}

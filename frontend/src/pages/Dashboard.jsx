import { Link } from 'react-router-dom'
import { ArrowRight, CalendarDays, Plus, Send } from 'lucide-react'
import { useSession } from '../context/session'
import { Load } from '../components/UI'
import Bay from '../components/Bay'
import { money } from '../utils/format'
import { AccountCards } from './Accounts'
import { Activity } from './History'

export default function Dashboard() {
  const { user } = useSession()
  const today = new Date()
  const hour = today.getHours()
  const greeting = hour < 12 ? 'morning' : hour < 17 ? 'afternoon' : 'evening'
  return (
    <>
      <div className="heading">
        <h1>
          Good {greeting}, {user.fullName.split(/\s/)[0]}
        </h1>
        <div className="muted flex gap-2 items-center text-sm">
          <CalendarDays size={16} />
          {today.toLocaleDateString('en-IN', {
            weekday: 'long',
            day: 'numeric',
            month: 'long',
            year: 'numeric',
          })}
        </div>
      </div>
      <Load path="/accounts">
        {({ totalBalance, accounts }) => (
          <>
            <section className={totalBalance.length > 11 ? 'balance large' : 'balance'}>
              <Bay />
              <p>Total available balance</p>
              <div className="amount">{money(totalBalance)}</div>
              <div className="actions">
                {accounts.length > 0 && (
                  <Link to="/transfer" className="btn mint">
                    <Send size={17} />
                    Transfer money
                  </Link>
                )}
                <Link to="/accounts/new" className={'btn ' + (accounts.length ? 'ghost' : 'mint')}>
                  <Plus size={18} />
                  Create account
                </Link>
              </div>
            </section>
            <div className="sectionTitle">
              <h2>
                My accounts <span className="count">{accounts.length}</span>
              </h2>
              <Link className="link" to="/accounts">
                View all <ArrowRight size={16} />
              </Link>
            </div>
            <AccountCards accounts={accounts.slice(0, 3)} />
          </>
        )}
      </Load>
      <div className="sectionTitle">
        <h2>Recent transactions</h2>
        <Link className="link" to="/history">
          View all <ArrowRight size={16} />
        </Link>
      </div>
      <Activity recent />
    </>
  )
}

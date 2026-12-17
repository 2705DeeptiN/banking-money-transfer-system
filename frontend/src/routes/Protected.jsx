import { NavLink, Navigate, Outlet, useLocation } from 'react-router-dom'
import { useEffect } from 'react'
import { ArrowLeftRight, History, Landmark, LayoutDashboard, LogOut, ShieldCheck } from 'lucide-react'
import { useSession } from '../context/session'
import Brand from '../components/Brand'

const links = [
  ['/', 'Dashboard', LayoutDashboard],
  ['/accounts', 'Accounts', Landmark],
  ['/transfer', 'Transfer', ArrowLeftRight],
  ['/history', 'History', History],
]

export default function Protected() {
  const { user, logout, pending } = useSession()
  const { pathname } = useLocation()
  useEffect(() => {
    window.scrollTo(0, 0)
    document.querySelector('#main')?.focus({ preventScroll: true })
  }, [pathname])
  if (!user) return <Navigate to="/login" replace />
  const initials = user.fullName
    .split(/\s+/)
    .slice(0, 2)
    .map((s) => s[0])
    .join('')
    .toUpperCase()
  return (
    <div className="shell">
      <aside>
        <Brand />
        <nav aria-label="Main">
          {links.map(([path, name, Icon]) => (
            <NavLink key={path} to={path} end={path === '/'}>
              <Icon size={20} />
              {name}
              {path === '/transfer' && pending && <span className="dot" aria-label="Transfer update" />}
            </NavLink>
          ))}
        </nav>
        <div className="sim">
          <ShieldCheck size={19} /> Simulated funds
        </div>
        <div className="profile">
          <div className="avatar">{initials}</div>
          <span className="truncate">{user.fullName}</span>
          <button aria-label="Sign out" title="Sign out" onClick={() => logout()}>
            <LogOut size={19} />
          </button>
        </div>
      </aside>
      <main id="main" tabIndex={-1} className="outline-none">
        <div className="wrap">
          <Outlet />
        </div>
      </main>
    </div>
  )
}

import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { ArrowRight, Eye, EyeOff, ShieldCheck } from 'lucide-react'
import { request } from '../api/client'
import { useSession } from '../context/session'
import { Alert } from '../components/UI'
import Brand from '../components/Brand'
import Bay from '../components/Bay'

export default function AuthPage({ register = false }) {
  const { user, signIn, notice } = useSession()
  const navigate = useNavigate()
  const [visible, toggle] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (user) return <Navigate to="/" replace />

  async function submit(event) {
    event.preventDefault()
    const { email, password, fullName, confirm } = Object.fromEntries(new FormData(event.currentTarget))
    if (register && fullName.trim().length < 2) return setError('Enter your full name.')
    if (new TextEncoder().encode(password).length > 72)
      return setError('Password exceeds 72 UTF-8 bytes.')
    if (register && password !== confirm) return setError('Passwords do not match.')
    setBusy(true)
    setError('')
    let created = false
    try {
      if (register) {
        await request('/auth/register', { body: { fullName: fullName.trim(), email, password } })
        created = true
      }
      signIn(await request('/auth/login', { body: { email, password } }))
      navigate('/', { replace: true })
    } catch (err) {
      setError(created ? 'Registration succeeded. Please sign in.' : err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="auth">
      <section className="scene">
        <Brand />
        <div className="authIntro">
          <h1>
            Every account.
            <br />
            One clear view.
          </h1>
          <p>Manage balances, send money and track activity.</p>
        </div>
        <Bay />
      </section>
      <section className="grid place-items-center p-6 sm:p-12">
        <div className="w-full max-w-[390px]">
          <h2 className="authTitle">{register ? 'Create your profile' : 'Welcome back'}</h2>
          <p className="muted mt-2">
            {register ? 'Get started with Harbor.' : 'Sign in to your Harbor account.'}
          </p>
          <form onSubmit={submit} className="fields mt-7">
            <Alert>{error || notice}</Alert>
            {register && (
              <label>
                Full name
                <input name="fullName" required minLength={2} maxLength={100} autoComplete="name" />
              </label>
            )}
            <label>
              Email address
              <input
                name="email"
                type="email"
                autoComplete="email"
                required
                maxLength={254}
                placeholder="name@example.com"
              />
            </label>
            <div>
              <label htmlFor="password">Password</label>
              <span className="relative block">
                <input
                  type={visible ? 'text' : 'password'}
                  name="password"
                  id="password"
                  required
                  minLength={10}
                  maxLength={72}
                  autoComplete={register ? 'new-password' : 'current-password'}
                  className="pr-12"
                  placeholder={register ? 'At least 10 characters' : 'Enter your password'}
                />
                <button
                  className="eye"
                  type="button"
                  aria-label={visible ? 'Hide password' : 'Show password'}
                  onClick={() => toggle(!visible)}
                >
                  {visible ? <EyeOff size={19} /> : <Eye size={19} />}
                </button>
              </span>
            </div>
            {register && (
              <label>
                Confirm password
                <input
                  name="confirm"
                  type={visible ? 'text' : 'password'}
                  required
                  autoComplete="new-password"
                />
              </label>
            )}
            <button className="btn" disabled={busy}>
              {busy ? 'Please wait…' : register ? 'Register' : 'Sign in'}
              <ArrowRight size={17} />
            </button>
          </form>
          <p className="mt-6 text-center">
            {register ? 'Already registered?' : 'New to Harbor?'}{' '}
            <Link className="link" to={register ? '/login' : '/register'}>
              {register ? 'Sign in' : 'Register'}
            </Link>
          </p>
          <p className="muted mt-10 flex items-center justify-center gap-2 text-xs">
            <ShieldCheck size={16} /> Banking simulator · No real money
          </p>
        </div>
      </section>
    </main>
  )
}

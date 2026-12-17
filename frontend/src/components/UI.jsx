import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowLeft, LoaderCircle } from 'lucide-react'
import { useSession } from '../context/session'

export function Alert({ children }) {
  return (
    children && (
      <p className="alert" role="alert">
        {children}
      </p>
    )
  )
}

export function Back({ to, children }) {
  return (
    <Link className="back" to={to}>
      <ArrowLeft size={16} />
      {children}
    </Link>
  )
}

export function Load({ path, children }) {
  const { revision } = useSession()
  return (
    <Query key={revision + path} path={path}>
      {children}
    </Query>
  )
}

function Query({ path, children }) {
  const { api } = useSession()
  const [state, set] = useState({})
  const [retry, setRetry] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    const signal = controller.signal
    api(path, { signal })
      .then((data) => {
        if (!signal.aborted) set({ data })
      })
      .catch((error) => {
        if (!signal.aborted) set({ error })
      })
    return () => controller.abort()
  }, [api, path, retry])
  if (state.error)
    return (
      <div className="panel p-6">
        <Alert>{state.error.message}</Alert>
        <button
          className="btn secondary mt-3"
          onClick={() => {
            set({})
            setRetry((n) => n + 1)
          }}
        >
          Try again
        </button>
      </div>
    )
  if (!state.data)
    return (
      <div className="flex items-center gap-2 p-6 text-slate-600" role="status">
        <LoaderCircle size={18} className="animate-spin" /> Loading…
      </div>
    )
  return children(state.data)
}

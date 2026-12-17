import { useCallback, useEffect, useRef, useState } from 'react'
import { Session } from './session'
import { request } from '../api/client'

export default function SessionProvider({ children }) {
  const [session, setSession] = useState(null)
  const [notice, setNotice] = useState('')
  const [pending, setPending] = useState(null)
  const [revision, setRevision] = useState(0)
  const active = useRef(null)
  const busy = useRef(false)

  const logout = useCallback((reason = '') => {
    active.current = null
    busy.current = false
    setSession(null)
    setPending(null)
    setNotice(reason)
  }, [])

  const expire = useCallback(
    () => logout('Your session expired. Sign in again. Check history before repeating a transfer.'),
    [logout],
  )
  useEffect(() => {
    if (!session) return
    const timer = setTimeout(expire, session.expiresIn * 1000)
    return () => clearTimeout(timer)
  }, [expire, session])

  function signIn(result) {
    active.current = result
    setSession(result)
    setNotice('')
  }

  const api = useCallback(
    async (path, options) => {
      try {
        return await request(path, { ...options, token: session.accessToken })
      } catch (error) {
        if (error.status === 401 && active.current === session) expire()
        throw error
      }
    },
    [session, expire],
  )

  function refresh() {
    setRevision((n) => n + 1)
  }

  async function submitTransfer(attempt) {
    if (busy.current || active.current !== session) return
    busy.current = true
    setPending({ attempt, sending: true })
    try {
      const result = await api('/transfers', attempt)
      if (active.current !== session) return
      setPending({ receipt: result })
      refresh()
    } catch (error) {
      if (active.current !== session) return
      setPending({ attempt, message: error.message, uncertain: error.uncertain })
    } finally {
      if (active.current === session) busy.current = false
    }
  }

  return (
    <Session.Provider
      value={{
        user: session?.user,
        notice,
        signIn,
        logout,
        api,
        refresh,
        revision,
        pending,
        setPending,
        submitTransfer,
      }}
    >
      {children}
    </Session.Provider>
  )
}

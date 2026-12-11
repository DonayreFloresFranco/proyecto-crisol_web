import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import {
  ApiError,
  getCurrentUser,
  login as loginRequest,
  logout as logoutRequest,
  sessionExpiredEvent,
} from '../../api/auth.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [status, setStatus] = useState('loading')

  const refresh = useCallback(async () => {
    setStatus('loading')
    try {
      const currentUser = await getCurrentUser()
      setUser(currentUser)
      setStatus('ready')
      return currentUser
    } catch (error) {
      setUser(null)
      setStatus(error instanceof ApiError && error.status === 401 ? 'ready' : 'error')
      return null
    }
  }, [])

  useEffect(() => {
    refresh()
  }, [refresh])

  useEffect(() => {
    const handleExpiredSession = () => {
      setUser(null)
      setStatus('ready')
    }
    window.addEventListener(sessionExpiredEvent, handleExpiredSession)
    return () => window.removeEventListener(sessionExpiredEvent, handleExpiredSession)
  }, [])

  const signIn = useCallback(async (credentials) => {
    const identity = await loginRequest(credentials)
    setUser(identity)
    setStatus('ready')
    return identity
  }, [])

  const signOut = useCallback(async () => {
    try {
      await logoutRequest()
      setUser(null)
      setStatus('ready')
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        setUser(null)
        setStatus('ready')
        return
      }
      throw error
    }
  }, [])

  const value = useMemo(() => ({ user, status, login: signIn, logout: signOut, refresh }),
    [user, status, signIn, signOut, refresh])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth debe usarse dentro de AuthProvider.')
  return context
}

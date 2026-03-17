import { startTransition, useEffect, useState } from 'react'
import { AUTH_CLEARED_EVENT, clearStoredAuth, getStoredAuth, request, setStoredAuth } from '../api/client'
import { AuthContext } from './auth-context'

export function AuthProvider({ children }) {
  const [authState, setAuthState] = useState(() => getStoredAuth())

  const persistAuth = (payload) => {
    if (payload) {
      setStoredAuth(payload)
    } else {
      clearStoredAuth()
    }
    startTransition(() => setAuthState(payload))
  }

  const setAuthData = (payload) => {
    persistAuth(payload)
  }

  const logout = async (options = {}) => {
    if (options.remote !== false && authState?.token) {
      try {
        await request('/auth/logout', { method: 'POST' })
      } catch {
        // Even if the server-side revoke fails, local auth state must still be cleared.
      }
    }
    persistAuth(null)
  }

  const refreshProfile = async () => {
    const user = await request('/users/me')
    const next = authState ? { ...authState, user } : { token: null, user }
    persistAuth(next)
    return user
  }

  const updateUser = (user) => {
    const next = authState ? { ...authState, user } : { token: null, user }
    persistAuth(next)
  }

  useEffect(() => {
    const handleAuthCleared = () => {
      clearStoredAuth()
      startTransition(() => setAuthState(null))
    }

    window.addEventListener(AUTH_CLEARED_EVENT, handleAuthCleared)
    return () => window.removeEventListener(AUTH_CLEARED_EVENT, handleAuthCleared)
  }, [])

  const value = {
    token: authState?.token ?? null,
    user: authState?.user ?? null,
    isAuthenticated: Boolean(authState?.token),
    isAdmin: authState?.user?.role === 'ADMIN',
    setAuthData,
    updateUser,
    refreshProfile,
    logout,
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

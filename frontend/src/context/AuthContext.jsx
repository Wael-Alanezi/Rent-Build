import { useCallback, useEffect, useMemo, useState } from 'react'
import * as authApi from '../api/auth.js'
import { TOKEN_KEY, USER_KEY } from '../api/client.js'
import { AuthContext } from './auth.js'

function readStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY))
  } catch {
    return null
  }
}

export default function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredUser)
  const [checking, setChecking] = useState(Boolean(localStorage.getItem(TOKEN_KEY)))

  const saveSession = useCallback((data) => {
    localStorage.setItem(TOKEN_KEY, data.token)
    localStorage.setItem(USER_KEY, JSON.stringify(data.user))
    setUser(data.user)
  }, [])

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    setUser(null)
  }, [])

  useEffect(() => {
    if (!localStorage.getItem(TOKEN_KEY)) return
    authApi
      .fetchMe()
      .then((me) => {
        localStorage.setItem(USER_KEY, JSON.stringify(me))
        setUser(me)
      })
      .catch(() => logout())
      .finally(() => setChecking(false))
  }, [logout])

  const login = useCallback(
    async (email, password) => {
      const data = await authApi.login(email, password)
      saveSession(data)
      return data.user
    },
    [saveSession],
  )

  const register = useCallback(
    async (form) => {
      const data = await authApi.register(form)
      saveSession(data)
      return data.user
    },
    [saveSession],
  )

  const value = useMemo(
    () => ({ user, checking, login, register, logout }),
    [user, checking, login, register, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

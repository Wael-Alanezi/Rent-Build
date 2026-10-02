import { createContext, useContext } from 'react'

export const AuthContext = createContext(null)

export function useAuth() {
  return useContext(AuthContext)
}

export function homeFor(role) {
  if (role === 'OWNER') return '/owner'
  if (role === 'RENTER') return '/vehicles'
  if (role === 'ADMIN') return '/admin'
  return '/'
}

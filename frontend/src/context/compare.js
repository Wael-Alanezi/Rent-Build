import { createContext, useContext } from 'react'

export const MAX_COMPARE = 4

export const CompareContext = createContext(null)

export function useCompare() {
  return useContext(CompareContext)
}

import { useCallback, useEffect, useMemo, useState } from 'react'
import { CompareContext, MAX_COMPARE } from './compare.js'

const KEY = 'rb_compare'

function readStored() {
  try {
    const stored = JSON.parse(localStorage.getItem(KEY))
    return Array.isArray(stored) ? stored.slice(0, MAX_COMPARE) : []
  } catch {
    return []
  }
}

export default function CompareProvider({ children }) {
  const [items, setItems] = useState(readStored)

  useEffect(() => {
    localStorage.setItem(KEY, JSON.stringify(items))
  }, [items])

  const toggle = useCallback((vehicle) => {
    setItems((current) => {
      if (current.some((item) => item.id === vehicle.id)) {
        return current.filter((item) => item.id !== vehicle.id)
      }
      if (current.length >= MAX_COMPARE) return current
      return [...current, { id: vehicle.id, model: vehicle.model, photoId: vehicle.photoIds[0] || null }]
    })
  }, [])

  const remove = useCallback((id) => setItems((current) => current.filter((item) => item.id !== id)), [])
  const clear = useCallback(() => setItems([]), [])

  const value = useMemo(
    () => ({
      items,
      toggle,
      remove,
      clear,
      has: (id) => items.some((item) => item.id === id),
      full: items.length >= MAX_COMPARE,
    }),
    [items, toggle, remove, clear],
  )

  return <CompareContext.Provider value={value}>{children}</CompareContext.Provider>
}

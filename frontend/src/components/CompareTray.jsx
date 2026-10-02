import { Link, useLocation } from 'react-router'
import { MAX_COMPARE, useCompare } from '../context/compare.js'
import VehicleImage from './VehicleImage.jsx'

export default function CompareTray() {
  const { items, remove, clear } = useCompare()
  const location = useLocation()

  if (items.length === 0 || location.pathname === '/compare') return null

  const ids = items.map((item) => item.id).join(',')

  return (
    <div className="compare-tray" role="region" aria-label="Compare vehicles">
      <div className="container compare-tray-inner">
        <div className="compare-tray-items">
          {items.map((item) => (
            <div key={item.id} className="compare-chip">
              <VehicleImage photoId={item.photoId} alt={item.model} className="compare-chip-img" />
              <span>{item.model}</span>
              <button onClick={() => remove(item.id)} aria-label={`Remove ${item.model}`}>
                ×
              </button>
            </div>
          ))}
        </div>
        <div className="row">
          <span className="muted small">
            {items.length} of {MAX_COMPARE} selected
          </span>
          <button className="btn btn-ghost btn-sm" onClick={clear}>
            Clear
          </button>
          {items.length >= 2 ? (
            <Link to={`/compare?ids=${ids}`} className="btn btn-primary btn-sm">
              Compare now
            </Link>
          ) : (
            <span className="btn btn-primary btn-sm" aria-disabled="true" style={{ opacity: 0.55 }}>
              Pick at least 2
            </span>
          )}
        </div>
      </div>
    </div>
  )
}

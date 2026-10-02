import { Link } from 'react-router'
import { useCompare } from '../context/compare.js'
import { formatSAR, plural } from '../utils/format.js'
import VehicleImage from './VehicleImage.jsx'

export default function VehicleCard({ vehicle, dates }) {
  const compare = useCompare()
  const selected = compare.has(vehicle.id)
  const href = dates ? `/vehicles/${vehicle.id}?${dates}` : `/vehicles/${vehicle.id}`

  return (
    <article className="card vehicle-card">
      <Link to={href} className="vehicle-card-media">
        <VehicleImage photoId={vehicle.photoIds[0]} alt={vehicle.model} />
        <span className="vehicle-card-type">{vehicle.typeLabel}</span>
      </Link>
      <div className="vehicle-card-body">
        <Link to={href} className="vehicle-card-title">
          {vehicle.model}
        </Link>
        <p className="muted small">
          {vehicle.cityLabel} · {vehicle.area}
        </p>
        <div className="vehicle-card-footer">
          <div>
            <span className="vehicle-card-price">{formatSAR(vehicle.pricePerDay)}</span>
            <span className="muted small"> / day</span>
            <div className="muted small">Min. {plural(vehicle.minRentalDays, 'day')}</div>
          </div>
          <label className={selected ? 'compare-check checked' : 'compare-check'}>
            <input
              type="checkbox"
              checked={selected}
              disabled={!selected && compare.full}
              onChange={() => compare.toggle(vehicle)}
            />
            Compare
          </label>
        </div>
      </div>
    </article>
  )
}

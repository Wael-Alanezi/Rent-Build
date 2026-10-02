import { Link } from 'react-router'
import { formatRange, formatSAR, plural } from '../utils/format.js'
import StatusBadge from './StatusBadge.jsx'
import VehicleImage from './VehicleImage.jsx'

export default function BookingRow({ booking, person, children }) {
  return (
    <div className="card booking-row">
      <Link to={`/vehicles/${booking.vehicle.id}`} className="booking-thumb-link">
        <VehicleImage photoId={booking.vehicle.photoId} alt={booking.vehicle.model} className="booking-thumb" />
      </Link>
      <div className="booking-info">
        <div className="row">
          <Link to={`/vehicles/${booking.vehicle.id}`} className="booking-title">
            {booking.vehicle.model}
          </Link>
          <StatusBadge status={booking.status} />
        </div>
        <p className="muted small">
          {booking.vehicle.typeLabel} · {booking.vehicle.cityLabel}, {booking.vehicle.area}
          {person && ` · ${person}`}
        </p>
        <p className="booking-dates">
          {formatRange(booking.startDate, booking.endDate)} <span className="muted">({plural(booking.days, 'day')})</span>
        </p>
        <p className="booking-total">
          {formatSAR(booking.totalCost)}
          <span className="muted small"> · {formatSAR(booking.pricePerDay)} / day</span>
        </p>
      </div>
      <div className="booking-actions">{children}</div>
    </div>
  )
}

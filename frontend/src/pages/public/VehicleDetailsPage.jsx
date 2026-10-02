import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { errorMessage } from '../../api/client.js'
import { getVehicle } from '../../api/vehicles.js'
import { useCompare } from '../../context/compare.js'
import { formatSAR, plural } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import Spinner from '../../components/Spinner.jsx'
import StatusBadge from '../../components/StatusBadge.jsx'
import VehicleImage from '../../components/VehicleImage.jsx'
import BookingCard from './BookingCard.jsx'

export default function VehicleDetailsPage() {
  const { id } = useParams()
  return <VehicleDetails key={id} id={id} />
}

function VehicleDetails({ id }) {
  const compare = useCompare()
  const [vehicle, setVehicle] = useState(null)
  const [activePhoto, setActivePhoto] = useState(0)
  const [error, setError] = useState('')

  useEffect(() => {
    getVehicle(id)
      .then(setVehicle)
      .catch((err) => setError(errorMessage(err)))
  }, [id])

  if (error) {
    return (
      <div className="container page">
        <Alert>{error}</Alert>
        <Link to="/vehicles" className="btn btn-secondary">
          Back to search
        </Link>
      </div>
    )
  }
  if (!vehicle) return <Spinner />

  const specs = [
    ['Type', vehicle.typeLabel],
    ['Manufacture year', vehicle.manufactureYear],
    ['Capacity', vehicle.capacity || 'Not specified'],
    ['Location', `${vehicle.area}, ${vehicle.cityLabel}`],
    ['Minimum rental', plural(vehicle.minRentalDays, 'day')],
    ['Listed by', vehicle.owner.name],
  ]
  const selected = compare.has(vehicle.id)

  return (
    <div className="container page">
      <Link to="/vehicles" className="small">
        ← Back to search
      </Link>
      <div className="details-layout">
        <div className="stack">
          <div className="card gallery">
            <VehicleImage photoId={vehicle.photoIds[activePhoto]} alt={vehicle.model} className="gallery-main" />
            {vehicle.photoIds.length > 1 && (
              <div className="gallery-thumbs">
                {vehicle.photoIds.map((photoId, index) => (
                  <button key={photoId} className={index === activePhoto ? 'thumb active' : 'thumb'}
                    onClick={() => setActivePhoto(index)} aria-label={`Show photo ${index + 1}`}>
                    <VehicleImage photoId={photoId} alt="" className="thumb-img" />
                  </button>
                ))}
              </div>
            )}
          </div>

          <div className="card card-body">
            <div className="row">
              <span className="eyebrow">{vehicle.typeLabel}</span>
              <StatusBadge status={vehicle.availabilityStatus} />
            </div>
            <h1 className="details-title">{vehicle.model}</h1>
            <p className="muted">
              {vehicle.area}, {vehicle.cityLabel}
            </p>
            <h3>About this vehicle</h3>
            <p className="description">{vehicle.description}</p>
            <h3>Specifications</h3>
            <dl className="spec-list">
              {specs.map(([label, value]) => (
                <div key={label}>
                  <dt>{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
          </div>
        </div>

        <aside className="details-side">
          <div className="card card-body price-card">
            <div>
              <span className="price-big">{formatSAR(vehicle.pricePerDay)}</span>
              <span className="muted"> / day</span>
            </div>
            <p className="muted small">Minimum rental {plural(vehicle.minRentalDays, 'day')}</p>
            <BookingCard vehicle={vehicle} />
            <button className="btn btn-secondary btn-block" disabled={!selected && compare.full}
              onClick={() => compare.toggle(vehicle)}>
              {selected ? '✓ Added to compare' : 'Add to compare'}
            </button>
          </div>
        </aside>
      </div>
    </div>
  )
}

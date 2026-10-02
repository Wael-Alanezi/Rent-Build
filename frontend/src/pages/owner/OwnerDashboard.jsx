import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { deleteVehicle, listMyVehicles, setAvailability } from '../../api/vehicles.js'
import { listOwnerBookings } from '../../api/bookings.js'
import { errorMessage } from '../../api/client.js'
import { useAuth } from '../../context/auth.js'
import { formatSAR, plural } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Spinner from '../../components/Spinner.jsx'
import StatusBadge from '../../components/StatusBadge.jsx'
import VehicleImage from '../../components/VehicleImage.jsx'

export default function OwnerDashboard() {
  const { user } = useAuth()
  const [vehicles, setVehicles] = useState(null)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState(null)
  const [pending, setPending] = useState(0)

  useEffect(() => {
    listMyVehicles()
      .then(setVehicles)
      .catch((err) => setError(errorMessage(err)))
    listOwnerBookings('PENDING')
      .then((list) => setPending(list.length))
      .catch(() => {})
  }, [])

  const replace = (updated) => setVehicles((list) => list.map((v) => (v.id === updated.id ? updated : v)))

  const toggle = async (vehicle) => {
    setBusyId(vehicle.id)
    setError('')
    try {
      const next = vehicle.availabilityStatus === 'AVAILABLE' ? 'UNAVAILABLE' : 'AVAILABLE'
      replace(await setAvailability(vehicle.id, next))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusyId(null)
    }
  }

  const remove = async (vehicle) => {
    if (!window.confirm(`Delete "${vehicle.model}"? Renters will no longer see this listing.`)) return
    setBusyId(vehicle.id)
    setError('')
    try {
      await deleteVehicle(vehicle.id)
      setVehicles((list) => list.filter((v) => v.id !== vehicle.id))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusyId(null)
    }
  }

  if (!vehicles && !error) return <Spinner />

  const list = vehicles || []
  const available = list.filter((v) => v.active && v.availabilityStatus === 'AVAILABLE').length
  const hidden = list.filter((v) => !v.active).length

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>My equipment</h1>
          <p className="muted">Welcome back, {user.name}. Manage your listings, prices and availability.</p>
        </div>
        <Link to="/owner/vehicles/new" className="btn btn-primary">
          + List a vehicle
        </Link>
      </div>

      <Alert>{error}</Alert>

      <div className="grid grid-4 stats">
        <div className="card stat">
          <span className="stat-label">Listings</span>
          <span className="stat-value">{list.length}</span>
        </div>
        <div className="card stat">
          <span className="stat-label">Available now</span>
          <span className="stat-value">{available}</span>
        </div>
        <Link to="/owner/bookings" className="card stat stat-link">
          <span className="stat-label">Pending requests</span>
          <span className="stat-value">{pending}</span>
        </Link>
        <div className="card stat">
          <span className="stat-label">Hidden by admin</span>
          <span className="stat-value">{hidden}</span>
        </div>
      </div>

      {list.length === 0 ? (
        <EmptyState
          title="No listings yet"
          action={
            <Link to="/owner/vehicles/new" className="btn btn-primary">
              List your first vehicle
            </Link>
          }
        >
          Add your equipment with photos and a daily price so renters can find it.
        </EmptyState>
      ) : (
        <div className="stack">
          {list.map((vehicle) => (
            <div key={vehicle.id} className="card listing-row">
              <VehicleImage photoId={vehicle.photoIds[0]} alt={vehicle.model} className="listing-thumb" />
              <div className="listing-info">
                <div className="row">
                  <h3 className="listing-title">{vehicle.model}</h3>
                  <StatusBadge status={vehicle.active ? vehicle.availabilityStatus : 'HIDDEN'} />
                </div>
                <p className="muted small">
                  {vehicle.typeLabel} · {vehicle.cityLabel}, {vehicle.area} · {plural(vehicle.photoIds.length, 'photo')}
                </p>
                <p className="listing-price">
                  {formatSAR(vehicle.pricePerDay)} <span className="muted small">/ day</span>
                </p>
              </div>
              <div className="listing-actions">
                <button className="btn btn-secondary btn-sm" disabled={busyId === vehicle.id} onClick={() => toggle(vehicle)}>
                  {vehicle.availabilityStatus === 'AVAILABLE' ? 'Mark unavailable' : 'Mark available'}
                </button>
                <Link to={`/owner/vehicles/${vehicle.id}/edit`} className="btn btn-secondary btn-sm">
                  Edit
                </Link>
                <button className="btn btn-danger btn-sm" disabled={busyId === vehicle.id} onClick={() => remove(vehicle)}>
                  Delete
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

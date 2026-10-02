import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { errorMessage } from '../../api/client.js'
import { compareVehicles } from '../../api/vehicles.js'
import { useCompare } from '../../context/compare.js'
import { formatSAR, plural } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Spinner from '../../components/Spinner.jsx'
import StatusBadge from '../../components/StatusBadge.jsx'
import VehicleImage from '../../components/VehicleImage.jsx'

const ROWS = [
  ['Type', (v) => v.typeLabel],
  ['Location', (v) => `${v.area}, ${v.cityLabel}`],
  ['Manufacture year', (v) => v.manufactureYear],
  ['Capacity', (v) => v.capacity || '-'],
  ['Minimum rental', (v) => plural(v.minRentalDays, 'day')],
  ['Availability', (v) => <StatusBadge status={v.availabilityStatus} />],
  ['Owner', (v) => v.owner.name],
]

export default function ComparePage() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const compare = useCompare()
  const [loaded, setLoaded] = useState({ key: null, vehicles: [], error: '' })

  const fromUrl = (searchParams.get('ids') || '').split(',').filter(Boolean)
  const ids = fromUrl.length > 0 ? fromUrl : compare.items.map((item) => String(item.id))
  const idsKey = ids.join(',')
  const enough = ids.length >= 2

  useEffect(() => {
    if (!enough) return
    compareVehicles(idsKey.split(','))
      .then((vehicles) => setLoaded({ key: idsKey, vehicles, error: '' }))
      .catch((err) => setLoaded({ key: idsKey, vehicles: [], error: errorMessage(err) }))
  }, [idsKey, enough])

  const current = enough && loaded.key === idsKey
  const vehicles = current ? loaded.vehicles : []
  const error = current ? loaded.error : ''

  const removeColumn = (id) => {
    compare.remove(id)
    const remaining = ids.filter((value) => value !== String(id))
    navigate(`/compare?ids=${remaining.join(',')}`, { replace: true })
  }

  if (enough && !current) return <Spinner />

  if (vehicles.length < 2) {
    return (
      <div className="container page">
        <h1>Compare vehicles</h1>
        <Alert>{error}</Alert>
        <EmptyState
          title="Pick 2 to 4 vehicles to compare"
          action={
            <Link to="/vehicles" className="btn btn-primary">
              Browse equipment
            </Link>
          }
        >
          Tick “Compare” on any vehicle card, then come back here to see them side by side.
        </EmptyState>
      </div>
    )
  }

  const lowest = Math.min(...vehicles.map((v) => Number(v.pricePerDay)))

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>Compare vehicles</h1>
          <p className="muted">Side-by-side view of {vehicles.length} vehicles.</p>
        </div>
        <Link to="/vehicles" className="btn btn-secondary">
          Add more
        </Link>
      </div>
      <div className="card table-wrap">
        <table className="table compare-table">
          <thead>
            <tr>
              <th scope="col" className="compare-label-col">
                Vehicle
              </th>
              {vehicles.map((v) => (
                <th key={v.id} scope="col">
                  <div className="compare-head">
                    <VehicleImage photoId={v.photoIds[0]} alt={v.model} className="compare-img" />
                    <Link to={`/vehicles/${v.id}`} className="compare-model">
                      {v.model}
                    </Link>
                    <button className="btn btn-ghost btn-sm" onClick={() => removeColumn(v.id)}>
                      Remove
                    </button>
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            <tr>
              <th scope="row">Price per day</th>
              {vehicles.map((v) => (
                <td key={v.id} className={Number(v.pricePerDay) === lowest ? 'best-value' : undefined}>
                  <strong>{formatSAR(v.pricePerDay)}</strong>
                  {Number(v.pricePerDay) === lowest && <span className="badge badge-success">Lowest price</span>}
                </td>
              ))}
            </tr>
            {ROWS.map(([label, render]) => (
              <tr key={label}>
                <th scope="row">{label}</th>
                {vehicles.map((v) => (
                  <td key={v.id}>{render(v)}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

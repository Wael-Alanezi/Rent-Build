import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router'
import { errorMessage } from '../../api/client.js'
import { adminList, adminSetUserActive, adminSetVehicleActive } from '../../api/admin.js'
import { formatDateTime, formatRange, formatSAR } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import Pagination from '../../components/Pagination.jsx'
import Spinner from '../../components/Spinner.jsx'
import StatusBadge from '../../components/StatusBadge.jsx'

const TABS = [
  ['users', 'Users'],
  ['vehicles', 'Vehicles'],
  ['bookings', 'Bookings'],
  ['audit-logs', 'Audit log'],
]

export default function AdminPage() {
  const [tab, setTab] = useState('users')

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>Admin console</h1>
          <p className="muted">Moderate accounts and listings, and review platform activity.</p>
        </div>
      </div>
      <div className="tabs" role="tablist">
        {TABS.map(([value, label]) => (
          <button key={value} role="tab" aria-selected={tab === value} className={tab === value ? 'tab active' : 'tab'}
            onClick={() => setTab(value)}>
            {label}
          </button>
        ))}
      </div>
      <AdminTable key={tab} resource={tab} />
    </div>
  )
}

function AdminTable({ resource }) {
  const [filters, setFilters] = useState({ page: 0 })
  const [loaded, setLoaded] = useState({ key: null, data: null })
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busyId, setBusyId] = useState(null)
  const key = JSON.stringify(filters)

  const load = useCallback(
    () =>
      adminList(resource, { ...JSON.parse(key), size: 15 })
        .then((data) => setLoaded({ key, data }))
        .catch((err) => setError(errorMessage(err))),
    [resource, key],
  )

  useEffect(() => {
    load()
  }, [load])

  const toggle = async (row, action) => {
    setBusyId(row.id)
    setError('')
    setNotice('')
    try {
      if (resource === 'users') {
        await action(row.id, !row.active)
        setNotice(`${row.name} is now ${row.active ? 'deactivated' : 'active'}.`)
      } else {
        await action(row.id, !row.active)
        setNotice(`${row.model} is now ${row.active ? 'hidden' : 'visible'}.`)
      }
      await load()
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusyId(null)
    }
  }

  const data = loaded.data
  const loading = loaded.key !== key && !data

  return (
    <>
      {resource === 'users' && (
        <div className="row admin-filters">
          <select className="input" value={filters.role || ''} aria-label="Filter by role"
            onChange={(e) => setFilters({ page: 0, q: filters.q, role: e.target.value || undefined })}>
            <option value="">All roles</option>
            <option value="ADMIN">Admins</option>
            <option value="OWNER">Owners</option>
            <option value="RENTER">Renters</option>
          </select>
          <input className="input" placeholder="Search name or email" aria-label="Search users" defaultValue={filters.q || ''}
            onKeyDown={(e) => {
              if (e.key === 'Enter') setFilters({ page: 0, role: filters.role, q: e.target.value || undefined })
            }} />
        </div>
      )}
      {resource === 'bookings' && (
        <div className="row admin-filters">
          <select className="input" value={filters.status || ''} aria-label="Filter by status"
            onChange={(e) => setFilters({ page: 0, status: e.target.value || undefined })}>
            <option value="">All statuses</option>
            {['PENDING', 'APPROVED', 'CONFIRMED', 'REJECTED', 'CANCELLED', 'EXPIRED'].map((s) => (
              <option key={s} value={s}>
                {s.charAt(0) + s.slice(1).toLowerCase()}
              </option>
            ))}
          </select>
        </div>
      )}
      <Alert type="success">{notice}</Alert>
      <Alert>{error}</Alert>
      {loading && <Spinner />}
      {data && (
        <>
          <p className="muted small">{data.totalElements} records</p>
          <div className="card table-wrap">
            <table className="table">
              {resource === 'users' && <UsersRows rows={data.content} busyId={busyId} onToggle={(r) => toggle(r, adminSetUserActive)} />}
              {resource === 'vehicles' && (
                <VehiclesRows rows={data.content} busyId={busyId} onToggle={(r) => toggle(r, adminSetVehicleActive)} />
              )}
              {resource === 'bookings' && <BookingsRows rows={data.content} />}
              {resource === 'audit-logs' && <AuditRows rows={data.content} />}
            </table>
          </div>
          <Pagination page={data.page} totalPages={data.totalPages} hasNext={data.hasNext} onChange={(page) => setFilters({ ...filters, page })} />
        </>
      )}
    </>
  )
}

function UsersRows({ rows, busyId, onToggle }) {
  return (
    <>
      <thead>
        <tr>
          <th>Name</th>
          <th>Email</th>
          <th>Role</th>
          <th>Status</th>
          <th>Joined</th>
          <th />
        </tr>
      </thead>
      <tbody>
        {rows.map((u) => (
          <tr key={u.id}>
            <td>
              <strong>{u.name}</strong>
              {u.demoProtected && <span className="muted small"> · demo</span>}
            </td>
            <td>{u.email}</td>
            <td>
              <span className="role-chip">{u.role}</span>
            </td>
            <td>
              <StatusBadge status={u.active ? 'ACTIVE' : 'INACTIVE'} />
            </td>
            <td className="nowrap">{formatDateTime(u.createdAt)}</td>
            <td className="nowrap">
              {u.role !== 'ADMIN' && (
                <button className={u.active ? 'btn btn-danger btn-sm' : 'btn btn-secondary btn-sm'}
                  disabled={busyId === u.id} onClick={() => onToggle(u)}>
                  {u.active ? 'Deactivate' : 'Activate'}
                </button>
              )}
            </td>
          </tr>
        ))}
      </tbody>
    </>
  )
}

function VehiclesRows({ rows, busyId, onToggle }) {
  return (
    <>
      <thead>
        <tr>
          <th>Vehicle</th>
          <th>Owner</th>
          <th>Location</th>
          <th>Price / day</th>
          <th>Listing</th>
          <th />
        </tr>
      </thead>
      <tbody>
        {rows.map((v) => (
          <tr key={v.id}>
            <td>
              <Link to={`/vehicles/${v.id}`}>{v.model}</Link>
              <div className="muted small">{v.typeLabel}</div>
            </td>
            <td>{v.owner.name}</td>
            <td>{v.cityLabel}</td>
            <td className="nowrap">{formatSAR(v.pricePerDay)}</td>
            <td>
              <StatusBadge status={v.active ? v.availabilityStatus : 'HIDDEN'} />
            </td>
            <td className="nowrap">
              <button className={v.active ? 'btn btn-danger btn-sm' : 'btn btn-secondary btn-sm'}
                disabled={busyId === v.id} onClick={() => onToggle(v)}>
                {v.active ? 'Hide listing' : 'Restore'}
              </button>
            </td>
          </tr>
        ))}
      </tbody>
    </>
  )
}

function BookingsRows({ rows }) {
  return (
    <>
      <thead>
        <tr>
          <th>#</th>
          <th>Vehicle</th>
          <th>Renter</th>
          <th>Dates</th>
          <th>Total</th>
          <th>Status</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((b) => (
          <tr key={b.id}>
            <td>{b.id}</td>
            <td>
              {b.vehicle.model}
              <div className="muted small">Owner: {b.vehicle.owner.name}</div>
            </td>
            <td>{b.renter.name}</td>
            <td className="nowrap">{formatRange(b.startDate, b.endDate)}</td>
            <td className="nowrap">{formatSAR(b.totalCost)}</td>
            <td>
              <StatusBadge status={b.status} />
            </td>
          </tr>
        ))}
      </tbody>
    </>
  )
}

function AuditRows({ rows }) {
  return (
    <>
      <thead>
        <tr>
          <th>When</th>
          <th>Who</th>
          <th>Action</th>
          <th>Target</th>
          <th>Details</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((a) => (
          <tr key={a.id}>
            <td className="nowrap">{formatDateTime(a.createdAt)}</td>
            <td>{a.actorName}</td>
            <td>
              <code className="audit-action">{a.action}</code>
            </td>
            <td className="nowrap">
              {a.entityType} #{a.entityId}
            </td>
            <td className="small">{a.details}</td>
          </tr>
        ))}
      </tbody>
    </>
  )
}

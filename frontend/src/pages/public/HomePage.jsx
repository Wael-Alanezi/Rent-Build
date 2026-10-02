import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { fetchMeta, searchVehicles } from '../../api/vehicles.js'
import { useAuth } from '../../context/auth.js'
import VehicleCard from '../../components/VehicleCard.jsx'

const STEPS = [
  ['1', 'Search and compare', 'Filter by type, city, price and dates, then compare up to four machines side by side.'],
  ['2', 'Request a booking', 'Pick your dates and see the total cost instantly. The owner approves or declines.'],
  ['3', 'Pay and get to work', 'Pay securely online once approved. Your dates are locked, with no double bookings.'],
]

export default function HomePage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const [meta, setMeta] = useState(null)
  const [featured, setFeatured] = useState([])
  const [total, setTotal] = useState(null)
  const [approximate, setApproximate] = useState(false)
  const [query, setQuery] = useState({ type: '', city: '' })

  useEffect(() => {
    fetchMeta().then(setMeta).catch(() => {})
    searchVehicles({ size: 4 })
      .then((page) => {
        setFeatured(page.content)
        setTotal(page.totalElements)
        setApproximate(page.approximate)
      })
      .catch(() => {})
  }, [])

  const search = (e) => {
    e.preventDefault()
    const params = new URLSearchParams()
    if (query.type) params.set('type', query.type)
    if (query.city) params.set('city', query.city)
    navigate(`/vehicles${params.toString() ? `?${params}` : ''}`)
  }

  return (
    <>
      <section className="hero">
        <div className="container hero-inner">
          <div className="hero-copy">
            <span className="eyebrow light">Construction equipment marketplace</span>
            <h1>Rent the right machine for every job site</h1>
            <p>
              Excavators, cranes, loaders and more from trusted owners across Saudi Arabia. Compare prices, book online
              and pay securely.
            </p>
            <form className="hero-search" onSubmit={search}>
              <label className="sr-only" htmlFor="hero-type">
                Vehicle type
              </label>
              <select id="hero-type" className="input" value={query.type}
                onChange={(e) => setQuery({ ...query, type: e.target.value })}>
                <option value="">Any vehicle type</option>
                {meta?.vehicleTypes.map((t) => (
                  <option key={t.value} value={t.value}>
                    {t.label}
                  </option>
                ))}
              </select>
              <label className="sr-only" htmlFor="hero-city">
                City
              </label>
              <select id="hero-city" className="input" value={query.city}
                onChange={(e) => setQuery({ ...query, city: e.target.value })}>
                <option value="">Any city</option>
                {meta?.cities.map((c) => (
                  <option key={c.value} value={c.value}>
                    {c.label}
                  </option>
                ))}
              </select>
              <button className="btn btn-accent">Search</button>
            </form>
            {total !== null && (
              <p className="hero-note">
                {total.toLocaleString('en-US')}
                {approximate ? '+' : ''} machines available to book right now
              </p>
            )}
          </div>
        </div>
      </section>

      <section className="container section">
        <div className="section-head">
          <h2>Recently listed</h2>
          <Link to="/vehicles">View all equipment →</Link>
        </div>
        <div className="grid grid-4">
          {featured.map((vehicle) => (
            <VehicleCard key={vehicle.id} vehicle={vehicle} />
          ))}
        </div>
      </section>

      <section className="container section">
        <h2>How it works</h2>
        <div className="grid grid-3">
          {STEPS.map(([number, title, text]) => (
            <div key={number} className="card card-body step">
              <span className="step-number">{number}</span>
              <h3>{title}</h3>
              <p className="muted">{text}</p>
            </div>
          ))}
        </div>
      </section>

      {!user && (
        <section className="container section">
          <div className="owner-cta">
            <div>
              <h2>Own construction equipment?</h2>
              <p>List your machines for free, set your own daily price and accept the bookings that suit you.</p>
            </div>
            <Link to="/register" className="btn btn-accent">
              Start listing
            </Link>
          </div>
        </section>
      )}
    </>
  )
}

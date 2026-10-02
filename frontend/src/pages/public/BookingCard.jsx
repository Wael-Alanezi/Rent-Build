import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router'
import { errorMessage, fieldErrors } from '../../api/client.js'
import { checkAvailability, createBooking, fetchBookedRanges } from '../../api/bookings.js'
import { startConversation } from '../../api/conversations.js'
import { useAuth } from '../../context/auth.js'
import { formatRange, formatSAR, plural, todayIso } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'

export default function BookingCard({ vehicle }) {
  const { user } = useAuth()
  const location = useLocation()

  if (!user) {
    return (
      <div className="booking-box">
        <p className="small muted">Log in with a renter account to request this vehicle.</p>
        <Link to="/login" state={{ from: location.pathname + location.search }} className="btn btn-primary btn-block">
          Log in to book
        </Link>
      </div>
    )
  }
  if (user.id === vehicle.owner.id) {
    return (
      <div className="booking-box">
        <p className="small muted">This is your listing.</p>
        <Link to={`/owner/vehicles/${vehicle.id}/edit`} className="btn btn-secondary btn-block">
          Edit listing
        </Link>
      </div>
    )
  }
  if (user.role !== 'RENTER') {
    return <p className="small muted booking-box">Only renter accounts can book vehicles.</p>
  }
  return (
    <>
      {vehicle.availabilityStatus === 'AVAILABLE' ? (
        <BookingForm vehicle={vehicle} />
      ) : (
        <Alert type="warning">This vehicle is not available for booking right now.</Alert>
      )}
      <MessageOwnerButton vehicle={vehicle} />
    </>
  )
}

function MessageOwnerButton({ vehicle }) {
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const open = async () => {
    setBusy(true)
    setError('')
    try {
      const conversation = await startConversation(vehicle.id)
      navigate(`/messages/${conversation.id}`)
    } catch (err) {
      setError(errorMessage(err))
      setBusy(false)
    }
  }

  return (
    <>
      {error && <p className="field-error">{error}</p>}
      <button type="button" className="btn btn-secondary btn-block" disabled={busy} onClick={open}>
        Message {vehicle.owner.name.split(' ')[0]}
      </button>
    </>
  )
}

function BookingForm({ vehicle }) {
  const [searchParams] = useSearchParams()
  const [dates, setDates] = useState({
    startDate: searchParams.get('startDate') || '',
    endDate: searchParams.get('endDate') || '',
  })
  const [quote, setQuote] = useState({ key: '', data: null, error: '', errors: {} })
  const [ranges, setRanges] = useState([])
  const [submitting, setSubmitting] = useState(false)
  const [result, setResult] = useState(null)
  const [submitError, setSubmitError] = useState('')
  const [refresh, setRefresh] = useState(0)

  const key = dates.startDate && dates.endDate ? `${dates.startDate}|${dates.endDate}|${refresh}` : ''

  useEffect(() => {
    fetchBookedRanges(vehicle.id).then(setRanges).catch(() => {})
  }, [vehicle.id, refresh])

  useEffect(() => {
    if (!key) return
    const [startDate, endDate] = key.split('|')
    checkAvailability(vehicle.id, startDate, endDate)
      .then((data) => setQuote({ key, data, error: '', errors: {} }))
      .catch((err) => setQuote({ key, data: null, error: errorMessage(err), errors: fieldErrors(err) }))
  }, [key, vehicle.id])

  const current = key && quote.key === key ? quote : { data: null, error: '', errors: {} }

  const change = (e) => {
    setSubmitError('')
    setDates({ ...dates, [e.target.name]: e.target.value })
  }

  const submit = async (e) => {
    e.preventDefault()
    setSubmitting(true)
    setSubmitError('')
    try {
      setResult(await createBooking(vehicle.id, dates.startDate, dates.endDate))
    } catch (err) {
      setSubmitError(errorMessage(err))
      setRefresh((n) => n + 1)
    } finally {
      setSubmitting(false)
    }
  }

  if (result) {
    return (
      <div className="booking-box">
        <Alert type="success">
          Request sent for {formatRange(result.startDate, result.endDate)}. The owner will review it soon.
        </Alert>
        <Link to="/bookings" className="btn btn-primary btn-block">
          View my bookings
        </Link>
      </div>
    )
  }

  return (
    <form className="booking-box" onSubmit={submit} noValidate>
      <div className="date-pair">
        <div className="field">
          <label htmlFor="startDate">Start date</label>
          <input id="startDate" name="startDate" type="date" className={current.errors.startDate ? 'input has-error' : 'input'}
            min={todayIso()} value={dates.startDate} onChange={change} />
        </div>
        <div className="field">
          <label htmlFor="endDate">End date</label>
          <input id="endDate" name="endDate" type="date" className={current.errors.endDate ? 'input has-error' : 'input'}
            min={dates.startDate || todayIso()} value={dates.endDate} onChange={change} />
        </div>
      </div>

      {current.error && <p className="field-error">{current.error}</p>}
      {current.data && (
        <div className={current.data.available ? 'quote' : 'quote quote-unavailable'}>
          <div className="row row-between">
            <span>
              {formatSAR(current.data.pricePerDay)} × {plural(current.data.days, 'day')}
            </span>
            <strong>{formatSAR(current.data.totalCost)}</strong>
          </div>
          <span className="small">{current.data.message}</span>
        </div>
      )}

      <Alert>{submitError}</Alert>
      <button className="btn btn-primary btn-block" disabled={submitting || !current.data?.available}>
        {submitting ? 'Sending request...' : 'Request booking'}
      </button>
      <p className="small muted">You will not be charged until the owner approves.</p>

      {ranges.length > 0 && (
        <div className="booked-ranges">
          <span className="small muted">Already booked</span>
          <ul>
            {ranges.map((r) => (
              <li key={`${r.startDate}-${r.endDate}`}>{formatRange(r.startDate, r.endDate)}</li>
            ))}
          </ul>
        </div>
      )}
    </form>
  )
}

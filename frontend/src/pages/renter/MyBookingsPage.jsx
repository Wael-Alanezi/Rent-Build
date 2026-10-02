import { useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { errorMessage } from '../../api/client.js'
import { cancelBooking, listMyBookings } from '../../api/bookings.js'
import Alert from '../../components/Alert.jsx'
import BookingRow from '../../components/BookingRow.jsx'
import Countdown from '../../components/Countdown.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Spinner from '../../components/Spinner.jsx'

export default function MyBookingsPage() {
  const location = useLocation()
  const [bookings, setBookings] = useState(null)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState(null)

  useEffect(() => {
    listMyBookings()
      .then(setBookings)
      .catch((err) => setError(errorMessage(err)))
  }, [])

  const cancel = async (booking) => {
    if (!window.confirm('Cancel this booking request?')) return
    setBusyId(booking.id)
    setError('')
    try {
      const updated = await cancelBooking(booking.id)
      setBookings((list) => list.map((b) => (b.id === updated.id ? updated : b)))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusyId(null)
    }
  }

  if (!bookings && !error) return <Spinner />

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>My bookings</h1>
          <p className="muted">Track your requests, approvals and confirmed rentals.</p>
        </div>
        <Link to="/vehicles" className="btn btn-primary">
          Find equipment
        </Link>
      </div>
      <Alert type="success">{location.state?.notice}</Alert>
      <Alert>{error}</Alert>
      {bookings && bookings.length === 0 && (
        <EmptyState
          title="No bookings yet"
          action={
            <Link to="/vehicles" className="btn btn-primary">
              Browse equipment
            </Link>
          }
        >
          When you request a vehicle, it will show up here.
        </EmptyState>
      )}
      <div className="stack">
        {bookings?.map((booking) => (
          <BookingRow key={booking.id} booking={booking} person={`Owner: ${booking.vehicle.owner.name}`}>
            {booking.status === 'PENDING' && <span className="small muted">Waiting for the owner</span>}
            {booking.status === 'APPROVED' && (
              <>
                <Countdown until={booking.approvedUntil} />
                <Link to={`/payments/${booking.id}`} className="btn btn-accent btn-sm">
                  Pay now
                </Link>
              </>
            )}
            {booking.status === 'CONFIRMED' && <span className="badge badge-success">Paid</span>}
            {(booking.status === 'PENDING' || booking.status === 'APPROVED') && (
              <button className="btn btn-danger btn-sm" disabled={busyId === booking.id} onClick={() => cancel(booking)}>
                Cancel
              </button>
            )}
          </BookingRow>
        ))}
      </div>
    </div>
  )
}

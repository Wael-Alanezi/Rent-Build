import { useCallback, useEffect, useState } from 'react'
import { errorMessage } from '../../api/client.js'
import { approveBooking, listOwnerBookings, rejectBooking } from '../../api/bookings.js'
import Alert from '../../components/Alert.jsx'
import BookingRow from '../../components/BookingRow.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import Spinner from '../../components/Spinner.jsx'

const TABS = [
  ['PENDING', 'Pending'],
  ['APPROVED', 'Awaiting payment'],
  ['CONFIRMED', 'Confirmed'],
  ['', 'All'],
]

export default function BookingRequestsPage() {
  const [tab, setTab] = useState('PENDING')
  const [loaded, setLoaded] = useState({ tab: null, bookings: [] })
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busyId, setBusyId] = useState(null)

  const load = useCallback((status) => {
    return listOwnerBookings(status)
      .then((bookings) => setLoaded({ tab: status, bookings }))
      .catch((err) => setError(errorMessage(err)))
  }, [])

  useEffect(() => {
    load(tab)
  }, [tab, load])

  const decide = async (booking, action) => {
    setBusyId(booking.id)
    setError('')
    setNotice('')
    try {
      if (action === 'approve') {
        await approveBooking(booking.id)
        await load(tab)
        setNotice(`Approved. ${booking.renter.name} has 24 hours to pay. Overlapping requests were declined automatically.`)
      } else {
        await rejectBooking(booking.id)
        await load(tab)
        setNotice('Request declined.')
      }
    } catch (err) {
      setError(errorMessage(err))
      await load(tab)
    } finally {
      setBusyId(null)
    }
  }

  const loading = loaded.tab !== tab

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>Booking requests</h1>
          <p className="muted">Approve or decline requests for your equipment.</p>
        </div>
      </div>
      <div className="tabs" role="tablist">
        {TABS.map(([value, label]) => (
          <button key={label} role="tab" aria-selected={tab === value} className={tab === value ? 'tab active' : 'tab'}
            onClick={() => setTab(value)}>
            {label}
          </button>
        ))}
      </div>
      <Alert type="success">{notice}</Alert>
      <Alert>{error}</Alert>
      {loading ? (
        <Spinner />
      ) : loaded.bookings.length === 0 ? (
        <EmptyState title="Nothing here yet">New requests from renters will appear in this list.</EmptyState>
      ) : (
        <div className="stack">
          {loaded.bookings.map((booking) => (
            <BookingRow key={booking.id} booking={booking} person={`Renter: ${booking.renter.name}`}>
              {booking.status === 'PENDING' && (
                <>
                  <button className="btn btn-success btn-sm" disabled={busyId === booking.id}
                    onClick={() => decide(booking, 'approve')}>
                    Approve
                  </button>
                  <button className="btn btn-danger btn-sm" disabled={busyId === booking.id}
                    onClick={() => decide(booking, 'reject')}>
                    Decline
                  </button>
                </>
              )}
            </BookingRow>
          ))}
        </div>
      )}
    </div>
  )
}

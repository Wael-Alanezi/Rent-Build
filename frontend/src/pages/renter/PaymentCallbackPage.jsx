import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { errorMessage } from '../../api/client.js'
import { verifyPayment } from '../../api/payments.js'
import { formatRange, formatSAR } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import Spinner from '../../components/Spinner.jsx'

export default function PaymentCallbackPage() {
  const [searchParams] = useSearchParams()
  const bookingId = searchParams.get('bookingId')
  const paymentId = searchParams.get('id')
  const providerMessage = searchParams.get('message')
  const [result, setResult] = useState({ booking: null, error: '' })

  useEffect(() => {
    if (!bookingId || !paymentId) return
    verifyPayment(bookingId, paymentId)
      .then((booking) => setResult({ booking, error: '' }))
      .catch((err) => setResult({ booking: null, error: errorMessage(err) }))
  }, [bookingId, paymentId])

  const missing = !bookingId || !paymentId
  const { booking, error } = result

  if (!missing && !booking && !error) {
    return (
      <div className="container page narrow">
        <h1>Confirming your payment</h1>
        <p className="muted">Please wait while we verify the payment with the provider.</p>
        <Spinner />
      </div>
    )
  }

  return (
    <div className="container page narrow">
      {booking ? (
        <div className="card card-body result-card">
          <span className="result-icon success">✓</span>
          <h1>Booking confirmed</h1>
          <p>
            {booking.vehicle.model} is yours for {formatRange(booking.startDate, booking.endDate)}. You paid{' '}
            {formatSAR(booking.totalCost)}.
          </p>
          <Link to="/bookings" className="btn btn-primary">
            View my bookings
          </Link>
        </div>
      ) : (
        <div className="card card-body result-card">
          <span className="result-icon failed">!</span>
          <h1>Payment not completed</h1>
          <Alert>{missing ? 'The payment details are missing from the link.' : error}</Alert>
          {providerMessage && <p className="muted small">Provider message: {providerMessage}</p>}
          {bookingId && (
            <Link to={`/payments/${bookingId}`} className="btn btn-primary">
              Try again
            </Link>
          )}
        </div>
      )}
    </div>
  )
}

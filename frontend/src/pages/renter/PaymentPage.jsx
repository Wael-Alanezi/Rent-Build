import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { errorMessage } from '../../api/client.js'
import { fetchPaymentConfig, getMyBooking, payWithMock } from '../../api/payments.js'
import { formatRange, formatSAR, plural } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import Countdown from '../../components/Countdown.jsx'
import Spinner from '../../components/Spinner.jsx'
import VehicleImage from '../../components/VehicleImage.jsx'

const MPF_VERSION = '1.15.0'
const MPF_BASE = `https://cdn.moyasar.com/mpf/${MPF_VERSION}`

function loadMoyasar() {
  if (window.Moyasar) return Promise.resolve(window.Moyasar)
  return new Promise((resolve, reject) => {
    if (!document.querySelector('link[data-moyasar]')) {
      const css = document.createElement('link')
      css.rel = 'stylesheet'
      css.href = `${MPF_BASE}/moyasar.css`
      css.dataset.moyasar = 'true'
      document.head.appendChild(css)
    }
    const script = document.createElement('script')
    script.src = `${MPF_BASE}/moyasar.js`
    script.onload = () => resolve(window.Moyasar)
    script.onerror = () => reject(new Error('Could not load the payment form. Check your connection and try again.'))
    document.body.appendChild(script)
  })
}

export default function PaymentPage() {
  const { bookingId } = useParams()
  const navigate = useNavigate()
  const formRef = useRef(null)
  const [booking, setBooking] = useState(null)
  const [config, setConfig] = useState(null)
  const [error, setError] = useState('')
  const [paying, setPaying] = useState(false)

  useEffect(() => {
    Promise.all([getMyBooking(bookingId), fetchPaymentConfig()])
      .then(([b, c]) => {
        setBooking(b)
        setConfig(c)
      })
      .catch((err) => setError(errorMessage(err)))
  }, [bookingId])

  const ready = booking && config && booking.status === 'APPROVED'

  useEffect(() => {
    if (!ready || config.provider !== 'MOYASAR') return
    loadMoyasar()
      .then((Moyasar) => {
        if (!formRef.current) return
        formRef.current.innerHTML = ''
        Moyasar.init({
          element: formRef.current,
          amount: Math.round(Number(booking.totalCost) * 100),
          currency: config.currency,
          description: `Rent & Build booking #${booking.id}`,
          publishable_api_key: config.publishableKey,
          callback_url: `${window.location.origin}/payments/callback?bookingId=${booking.id}`,
          methods: ['creditcard'],
          supported_networks: ['mada', 'visa', 'mastercard'],
          metadata: { booking_id: String(booking.id) },
        })
      })
      .catch((err) => setError(err.message))
  }, [ready, config, booking])

  const payMock = async () => {
    setPaying(true)
    setError('')
    try {
      await payWithMock(booking.id)
      navigate('/bookings', { state: { notice: 'Payment received. Your booking is confirmed.' } })
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setPaying(false)
    }
  }

  if (!booking && !error) return <Spinner />

  return (
    <div className="container page narrow">
      <Link to="/bookings" className="small">
        ← Back to my bookings
      </Link>
      <h1 style={{ marginTop: 12 }}>Complete payment</h1>
      <Alert>{error}</Alert>
      {booking && (
        <div className="payment-layout">
          <div className="card card-body payment-summary">
            <VehicleImage photoId={booking.vehicle.photoId} alt={booking.vehicle.model} className="payment-thumb" />
            <div>
              <h3>{booking.vehicle.model}</h3>
              <p className="muted small">
                {booking.vehicle.cityLabel}, {booking.vehicle.area} · Owner: {booking.vehicle.owner.name}
              </p>
              <p>
                {formatRange(booking.startDate, booking.endDate)} ({plural(booking.days, 'day')})
              </p>
              <div className="row row-between payment-total">
                <span>Total</span>
                <strong>{formatSAR(booking.totalCost)}</strong>
              </div>
              {booking.status === 'APPROVED' && <Countdown until={booking.approvedUntil} />}
            </div>
          </div>

          <div className="card card-body">
            {booking.status !== 'APPROVED' ? (
              <Alert type="info">
                {booking.status === 'CONFIRMED'
                  ? 'This booking is already paid and confirmed.'
                  : 'This booking is not awaiting payment.'}
              </Alert>
            ) : config?.provider === 'MOYASAR' ? (
              <>
                <h3>Pay securely with Moyasar</h3>
                <p className="muted small">mada, Visa and Mastercard accepted. Card details go straight to Moyasar.</p>
                <div ref={formRef} className="mysr-form" />
              </>
            ) : (
              <>
                <span className="badge badge-warning">Test mode</span>
                <h3 style={{ marginTop: 12 }}>Demo payment</h3>
                <p className="muted small">
                  This environment uses a simulated payment gateway. No card is charged. The server still verifies the
                  amount and booking exactly as it does for real Moyasar payments.
                </p>
                <button className="btn btn-accent btn-block" disabled={paying} onClick={payMock}>
                  {paying ? 'Processing...' : `Pay ${formatSAR(booking.totalCost)} (test mode)`}
                </button>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  )
}

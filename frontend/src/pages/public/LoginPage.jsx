import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router'
import { errorMessage, fieldErrors } from '../../api/client.js'
import { homeFor, useAuth } from '../../context/auth.js'
import Alert from '../../components/Alert.jsx'
import FormField from '../../components/FormField.jsx'

const DEMO_ACCOUNTS = [
  { label: 'Renter', email: 'renter1@rentbuild.sa' },
  { label: 'Owner', email: 'owner1@rentbuild.sa' },
  { label: 'Admin', email: 'admin@rentbuild.sa' },
]
const DEMO_PASSWORD = 'Password123!'

export default function LoginPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams] = useSearchParams()
  const [form, setForm] = useState({ email: '', password: '' })
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  if (user) return <Navigate to={homeFor(user.role)} replace />

  const change = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value })
    if (errors[e.target.name]) setErrors({ ...errors, [e.target.name]: undefined })
  }

  const submit = async (e) => {
    e.preventDefault()
    setSubmitting(true)
    setError('')
    setErrors({})
    try {
      const loggedIn = await login(form.email, form.password)
      navigate(location.state?.from || homeFor(loggedIn.role), { replace: true })
    } catch (err) {
      setError(errorMessage(err))
      setErrors(fieldErrors(err))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-page">
      <div className="card auth-card">
        <div className="card-body">
          <h1>Log in</h1>
          <p className="muted">Welcome back to Rent &amp; Build.</p>
          {searchParams.get('expired') && <Alert type="info">Your session ended. Please log in again.</Alert>}
          <Alert>{error}</Alert>
          <form onSubmit={submit} noValidate>
            <FormField label="Email" name="email" type="email" autoComplete="email" value={form.email}
              onChange={change} error={errors.email} />
            <FormField label="Password" name="password" type="password" autoComplete="current-password"
              value={form.password} onChange={change} error={errors.password} />
            <button className="btn btn-primary btn-block" disabled={submitting}>
              {submitting ? 'Logging in...' : 'Log in'}
            </button>
          </form>
          <p className="small muted" style={{ marginTop: 16 }}>
            New here? <Link to="/register">Create an account</Link>
          </p>
          <div className="demo-accounts">
            <p className="small muted">Try a demo account (password {DEMO_PASSWORD})</p>
            <div className="row">
              {DEMO_ACCOUNTS.map((account) => (
                <button key={account.email} type="button" className="btn btn-secondary btn-sm"
                  onClick={() => setForm({ email: account.email, password: DEMO_PASSWORD })}>
                  {account.label}
                </button>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}

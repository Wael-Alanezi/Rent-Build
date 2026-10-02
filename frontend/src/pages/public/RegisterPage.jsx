import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { errorMessage, fieldErrors } from '../../api/client.js'
import { homeFor, useAuth } from '../../context/auth.js'
import Alert from '../../components/Alert.jsx'
import FormField from '../../components/FormField.jsx'

const ROLES = [
  { value: 'RENTER', title: 'I want to rent', text: 'Find and book equipment for my projects' },
  { value: 'OWNER', title: 'I own equipment', text: 'List my vehicles and receive bookings' },
]

export default function RegisterPage() {
  const { user, register } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ name: '', email: '', phone: '', password: '', role: 'RENTER' })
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
      const created = await register(form)
      navigate(homeFor(created.role), { replace: true })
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
          <h1>Create your account</h1>
          <p className="muted">Join the construction equipment marketplace.</p>
          <Alert>{error}</Alert>
          <form onSubmit={submit} noValidate>
            <div className="role-options" role="radiogroup" aria-label="Account type">
              {ROLES.map((role) => (
                <label key={role.value} className={form.role === role.value ? 'role-option selected' : 'role-option'}>
                  <input type="radio" name="role" value={role.value} checked={form.role === role.value} onChange={change} />
                  <strong>{role.title}</strong>
                  <span className="small muted">{role.text}</span>
                </label>
              ))}
            </div>
            {errors.role && <p className="field-error">{errors.role}</p>}
            <FormField label="Full name" name="name" autoComplete="name" value={form.name} onChange={change}
              error={errors.name} />
            <FormField label="Email" name="email" type="email" autoComplete="email" value={form.email}
              onChange={change} error={errors.email} />
            <FormField label="Phone" name="phone" type="tel" autoComplete="tel" placeholder="+9665XXXXXXXX"
              value={form.phone} onChange={change} error={errors.phone} />
            <FormField label="Password" name="password" type="password" autoComplete="new-password"
              value={form.password} onChange={change} error={errors.password}
              hint="At least 8 characters with a letter and a number" />
            <button className="btn btn-primary btn-block" disabled={submitting}>
              {submitting ? 'Creating account...' : 'Create account'}
            </button>
          </form>
          <p className="small muted" style={{ marginTop: 16 }}>
            Already have an account? <Link to="/login">Log in</Link>
          </p>
        </div>
      </div>
    </div>
  )
}

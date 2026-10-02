import { useEffect, useState } from 'react'
import { Link, NavLink, useLocation, useNavigate } from 'react-router'
import { fetchSummary } from '../api/conversations.js'
import { useAuth } from '../context/auth.js'

const EMPTY = { unreadMessages: 0, pendingRequests: 0, awaitingPayment: 0 }

function Badge({ count }) {
  if (!count) return null
  return <span className="count-badge">{count > 99 ? '99+' : count}</span>
}

export default function Navbar() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const [summary, setSummary] = useState(EMPTY)

  const role = user?.role

  useEffect(() => {
    if (role !== 'OWNER' && role !== 'RENTER') return
    let active = true
    const load = () =>
      fetchSummary()
        .then((data) => active && setSummary(data))
        .catch(() => {})
    load()
    const timer = setInterval(load, 30000)
    return () => {
      active = false
      clearInterval(timer)
    }
  }, [role, location.pathname])

  const counts = role === 'OWNER' || role === 'RENTER' ? summary : EMPTY

  const handleLogout = () => {
    logout()
    navigate('/')
  }

  return (
    <header className="header">
      <div className="container header-inner">
        <Link to="/" className="logo" onClick={() => setOpen(false)}>
          <span className="logo-mark">RB</span>
          <span>
            Rent <em>&amp;</em> Build
          </span>
        </Link>
        <button className="menu-toggle" onClick={() => setOpen(!open)} aria-label="Toggle menu" aria-expanded={open}>
          Menu
        </button>
        <nav className={open ? 'nav open' : 'nav'} onClick={() => setOpen(false)}>
          <NavLink to="/vehicles" className="nav-link">
            Browse equipment
          </NavLink>
          <NavLink to="/compare" className="nav-link">
            Compare
          </NavLink>
          {role === 'RENTER' && (
            <NavLink to="/bookings" className="nav-link">
              My bookings <Badge count={counts.awaitingPayment} />
            </NavLink>
          )}
          {role === 'OWNER' && (
            <>
              <NavLink to="/owner" end className="nav-link">
                My equipment
              </NavLink>
              <NavLink to="/owner/bookings" className="nav-link">
                Requests <Badge count={counts.pendingRequests} />
              </NavLink>
            </>
          )}
          {(role === 'OWNER' || role === 'RENTER') && (
            <NavLink to="/messages" className="nav-link">
              Messages <Badge count={counts.unreadMessages} />
            </NavLink>
          )}
          {role === 'ADMIN' && (
            <NavLink to="/admin" className="nav-link">
              Admin console
            </NavLink>
          )}
          <div className="nav-right">
            {user ? (
              <>
                <span className="nav-user">
                  <span>{user.name}</span>
                  <span className="role-chip">{user.role}</span>
                </span>
                <button className="btn btn-secondary btn-sm" onClick={handleLogout}>
                  Log out
                </button>
              </>
            ) : (
              <>
                <NavLink to="/login" className="nav-link">
                  Log in
                </NavLink>
                <Link to="/register" className="btn btn-primary btn-sm">
                  Sign up
                </Link>
              </>
            )}
          </div>
        </nav>
      </div>
    </header>
  )
}

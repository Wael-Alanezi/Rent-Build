import { useState } from 'react'
import { Link, NavLink, useNavigate } from 'react-router'
import { useAuth } from '../context/auth.js'

export default function Navbar() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)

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
          <NavLink to="/" end className="nav-link">
            Home
          </NavLink>
          <NavLink to="/vehicles" className="nav-link">
            Browse equipment
          </NavLink>
          <NavLink to="/compare" className="nav-link">
            Compare
          </NavLink>
          {user?.role === 'RENTER' && (
            <NavLink to="/bookings" className="nav-link">
              My bookings
            </NavLink>
          )}
          {user?.role === 'OWNER' && (
            <>
              <NavLink to="/owner" end className="nav-link">
                My equipment
              </NavLink>
              <NavLink to="/owner/bookings" className="nav-link">
                Requests
              </NavLink>
            </>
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

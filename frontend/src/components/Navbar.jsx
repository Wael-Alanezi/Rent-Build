import { useState } from 'react'
import { Link, NavLink } from 'react-router'

export default function Navbar() {
  const [open, setOpen] = useState(false)

  return (
    <header className="header">
      <div className="container header-inner">
        <Link to="/" className="logo" onClick={() => setOpen(false)}>
          <span className="logo-mark">RB</span>
          <span>
            Rent <em>&amp;</em> Build
          </span>
        </Link>
        <button className="menu-toggle" onClick={() => setOpen(!open)} aria-label="Toggle menu">
          Menu
        </button>
        <nav className={open ? 'nav open' : 'nav'} onClick={() => setOpen(false)}>
          <NavLink to="/" end className="nav-link">
            Home
          </NavLink>
        </nav>
      </div>
    </header>
  )
}

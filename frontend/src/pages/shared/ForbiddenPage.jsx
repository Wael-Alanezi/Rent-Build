import { Link } from 'react-router'

export default function ForbiddenPage() {
  return (
    <div className="container page">
      <div className="empty-state">
        <h1>No access</h1>
        <p>Your account type does not have access to this page.</p>
        <Link to="/" className="btn btn-primary">
          Back to home
        </Link>
      </div>
    </div>
  )
}

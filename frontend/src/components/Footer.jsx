import { useEffect, useState } from 'react'
import client from '../api/client.js'

export default function Footer() {
  const [apiStatus, setApiStatus] = useState('CHECKING')

  useEffect(() => {
    client
      .get('/actuator/health')
      .then((res) => setApiStatus(res.data.status))
      .catch(() => setApiStatus('DOWN'))
  }, [])

  const dotClass = apiStatus === 'UP' ? 'status-dot up' : apiStatus === 'DOWN' ? 'status-dot down' : 'status-dot'

  return (
    <footer className="footer">
      <div className="container footer-inner">
        <span>Rent &amp; Build. Construction vehicle rentals across Saudi Arabia.</span>
        <span className={dotClass} data-testid="api-status">
          API: {apiStatus}
        </span>
      </div>
    </footer>
  )
}

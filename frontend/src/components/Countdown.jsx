import { useEffect, useState } from 'react'

function remaining(until) {
  return Math.max(0, new Date(until).getTime() - Date.now())
}

export default function Countdown({ until, prefix = 'Pay within' }) {
  const [ms, setMs] = useState(() => remaining(until))

  useEffect(() => {
    const timer = setInterval(() => setMs(remaining(until)), 30000)
    return () => clearInterval(timer)
  }, [until])

  if (ms <= 0) return <span className="countdown expired">Payment window closed</span>
  const hours = Math.floor(ms / 3600000)
  const minutes = Math.floor((ms % 3600000) / 60000)
  return (
    <span className="countdown">
      {prefix} {hours}h {minutes}m
    </span>
  )
}

const STYLES = {
  AVAILABLE: ['success', 'Available'],
  UNAVAILABLE: ['neutral', 'Unavailable'],
  HIDDEN: ['danger', 'Hidden by admin'],
  PENDING: ['warning', 'Pending'],
  APPROVED: ['info', 'Awaiting payment'],
  CONFIRMED: ['success', 'Confirmed'],
  REJECTED: ['danger', 'Rejected'],
  CANCELLED: ['neutral', 'Cancelled'],
  EXPIRED: ['neutral', 'Expired'],
  ACTIVE: ['success', 'Active'],
  INACTIVE: ['danger', 'Deactivated'],
}

export default function StatusBadge({ status }) {
  const [variant, label] = STYLES[status] || ['neutral', status]
  return <span className={`badge badge-${variant}`}>{label}</span>
}

export default function EmptyState({ title, children, action }) {
  return (
    <div className="card empty-state">
      <h3>{title}</h3>
      {children && <p>{children}</p>}
      {action}
    </div>
  )
}

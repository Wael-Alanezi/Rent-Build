export default function Pagination({ page, totalPages, hasNext, approximate = false, onChange }) {
  const nextExists = hasNext ?? page < totalPages - 1
  if (page === 0 && !nextExists) return null

  const lastKnown = approximate ? Math.max(totalPages - 1, nextExists ? page + 1 : page) : totalPages - 1
  const pages = []
  const start = Math.max(0, Math.min(page - 2, lastKnown - 4))
  const end = Math.min(lastKnown + 1, start + 5)
  for (let i = start; i < end; i++) pages.push(i)

  return (
    <nav className="pagination" aria-label="Pagination">
      <button className="btn btn-secondary btn-sm" disabled={page === 0} onClick={() => onChange(page - 1)}>
        ← Previous
      </button>
      {pages.map((p) => (
        <button
          key={p}
          className={p === page ? 'btn btn-primary btn-sm' : 'btn btn-ghost btn-sm'}
          aria-current={p === page ? 'page' : undefined}
          onClick={() => onChange(p)}
        >
          {p + 1}
        </button>
      ))}
      {approximate && nextExists && (
        <span className="muted" aria-hidden="true">
          …
        </span>
      )}
      <button className="btn btn-secondary btn-sm" disabled={!nextExists} onClick={() => onChange(page + 1)}>
        Next →
      </button>
    </nav>
  )
}

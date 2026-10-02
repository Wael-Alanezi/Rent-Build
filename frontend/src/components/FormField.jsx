export default function FormField({ label, name, error, hint, as = 'input', children, ...props }) {
  const id = `field-${name}`
  const className = error ? 'input has-error' : 'input'
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined

  let control
  if (as === 'select') {
    control = (
      <select id={id} name={name} className={className} aria-invalid={Boolean(error)} aria-describedby={describedBy} {...props}>
        {children}
      </select>
    )
  } else if (as === 'textarea') {
    control = (
      <textarea id={id} name={name} className={className} aria-invalid={Boolean(error)} aria-describedby={describedBy} {...props} />
    )
  } else {
    control = (
      <input id={id} name={name} className={className} aria-invalid={Boolean(error)} aria-describedby={describedBy} {...props} />
    )
  }

  return (
    <div className="field">
      {label && <label htmlFor={id}>{label}</label>}
      {control}
      {error ? (
        <span id={`${id}-error`} className="field-error">
          {error}
        </span>
      ) : (
        hint && (
          <span id={`${id}-hint`} className="field-hint">
            {hint}
          </span>
        )
      )}
    </div>
  )
}

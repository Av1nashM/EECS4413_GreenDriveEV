import { useId, useState } from 'react'

// Five stars; `value` can be fractional (4.5 fills four and a half). Read-only.
export function StarDisplay({ value = 0, count, size = 'md' }) {
  const pct = Math.max(0, Math.min(5, Number(value))) / 5 * 100
  const unrated = count === 0 || (count == null && !value)
  const label = unrated
    ? 'Not rated yet'
    : `${Number(value).toFixed(1)} out of 5 stars${count != null ? ` from ${count} rating${count === 1 ? '' : 's'}` : ''}`
  return (
    <span className={`stars stars--${size}`} role="img" aria-label={label}>
      <span className="stars__empty" aria-hidden="true">★★★★★</span>
      <span className="stars__fill" aria-hidden="true" style={{ width: `${pct}%` }}>★★★★★</span>
    </span>
  )
}

/**
 * Clickable 1-5 star input built from radio buttons, so it works with the keyboard
 * (arrow keys) and screen readers without extra code.
 */
export function StarInput({ value = 0, onChange, disabled = false, legend = 'Rating' }) {
  const group = useId()
  const [hover, setHover] = useState(0)
  const shown = hover || value
  const words = ['', 'Poor', 'Fair', 'Good', 'Very good', 'Excellent']

  return (
    <fieldset className="star-input" disabled={disabled}>
      <legend>{legend}</legend>
      <div className="star-input__row" onMouseLeave={() => setHover(0)}>
        {[1, 2, 3, 4, 5].map((n) => (
          <label
            key={n}
            className={n <= shown ? 'is-on' : ''}
            onMouseEnter={() => setHover(n)}
            title={`${n} star${n > 1 ? 's' : ''}: ${words[n]}`}
          >
            <input
              type="radio"
              name={group}
              value={n}
              checked={value === n}
              onChange={() => onChange(n)}
            />
            <span aria-hidden="true">★</span>
            <span className="visually-hidden">{n} star{n > 1 ? 's' : ''}, {words[n]}</span>
          </label>
        ))}
        <span className="star-input__word" aria-live="polite">{words[shown] || 'Select a rating'}</span>
      </div>
    </fieldset>
  )
}

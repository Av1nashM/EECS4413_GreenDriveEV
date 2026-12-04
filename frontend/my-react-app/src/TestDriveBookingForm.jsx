import { useEffect, useState } from 'react'
import { API_BASE } from './apiConfig.js'

const bookingsUrl = `${API_BASE}/v1/test-drives`
const localDateTime = new Intl.DateTimeFormat('en-CA', {
  dateStyle: 'medium',
  timeStyle: 'short',
})

function localInputTime(instant) {
  if (!instant) return ''
  const date = new Date(instant)
  const offset = date.getTimezoneOffset() * 60_000
  return new Date(date.getTime() - offset).toISOString().slice(0, 19)
}

async function bookingRequest(url, token, options = {}) {
  const headers = { Authorization: `Bearer ${token}` }
  if (options.body) headers['Content-Type'] = 'application/json'
  const response = await fetch(url, { ...options, headers })
  if (response.status === 204) return null
  const body = await response.json().catch(() => null)
  if (!response.ok) {
    const error = new Error(body?.message || `Booking request failed (${response.status}).`)
    error.status = response.status
    throw error
  }
  return body
}

function BookingEditor({ booking, vehicleId, token, onSaved, onClose, onExpired }) {
  const [type, setType] = useState(booking?.type ?? 'VIRTUAL')
  const [licenceClass, setLicenceClass] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submit(event) {
    event.preventDefault()
    if (busy) return
    const form = new FormData(event.currentTarget)
    const start = new Date(form.get('startsAt'))
    if (!Number.isFinite(start.getTime()) || start.getTime() <= Date.now()) {
      setError('Choose a future date and time.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const saved = await bookingRequest(booking ? `${bookingsUrl}/${booking.bookingId}` : bookingsUrl, token, {
        method: booking ? 'PUT' : 'POST',
        body: JSON.stringify({
          vehicleId, type, startsAt: start.toISOString(),
          address: type === 'AT_HOME' ? form.get('address').trim() : null,
          licenceClass, licenceExpiry: form.get('licenceExpiry'),
        }),
      })
      onSaved(saved)
    } catch (err) {
      if (err.status === 401) onExpired()
      else setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="card drive-card" onSubmit={submit} onChange={() => setError('')}>
      <fieldset disabled={busy}>
        <legend>{booking ? `Edit booking #${booking.bookingId}` : 'New test drive'}</legend>
        <label>
          Test drive type
          <select value={type} onChange={event => setType(event.target.value)}>
            <option value="VIRTUAL">Virtual</option>
            <option value="AT_HOME">At home</option>
          </select>
        </label>
        <label>
          Start date and time ({localDateTime.resolvedOptions().timeZone})
          <input type="datetime-local" name="startsAt" step="1"
                 defaultValue={localInputTime(booking?.startsAt)} required />
        </label>
        {type === 'AT_HOME' && (
          <label>
            Visit address
            <input name="address" defaultValue={booking?.address ?? ''}
                   autoComplete="street-address" maxLength={300} required />
          </label>
        )}
        <label>
          Driver’s licence class
          <select value={licenceClass} required onChange={event => setLicenceClass(event.target.value)}>
            <option value="">Select your class</option>
            <option value="G1">G1</option>
            <option value="G2">G2</option>
            <option value="G">G</option>
          </select>
        </label>
        {licenceClass === 'G1' && <p role="alert">A G2 or G licence is required to book.</p>}
        <label>
          Driver’s licence expiry date
          <input type="date" name="licenceExpiry" required />
        </label>
        {error && <p role="alert">{error}</p>}
        <div className="drive-actions">
          <button type="submit" className="btn btn--primary" disabled={licenceClass === 'G1'}>
            {busy ? 'Saving…' : booking ? 'Save changes' : 'Confirm booking'}
          </button>
          <button type="button" onClick={onClose}>Discard</button>
        </div>
      </fieldset>
    </form>
  )
}

function CustomerBookings({ vehicleId, token, onSignIn }) {
  const [bookings, setBookings] = useState(null)
  const [error, setError] = useState('')
  const [expired, setExpired] = useState(false)
  const [notice, setNotice] = useState('')
  // null shows the cards; 'new' or a booking object opens the editor.
  const [editor, setEditor] = useState(null)
  const [cancelling, setCancelling] = useState(null)
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    bookingRequest(`${bookingsUrl}?vehicleId=${encodeURIComponent(vehicleId)}`, token, {
      signal: controller.signal,
    }).then(rows => {
      if (!controller.signal.aborted) setBookings(rows)
    }).catch(err => {
      if (controller.signal.aborted) return
      if (err.status === 401) setExpired(true)
      else setError(err.message)
    })
    return () => controller.abort()
  }, [vehicleId, token, attempt])

  function saved(booking) {
    setBookings(current =>
      [...current.filter(item => item.bookingId !== booking.bookingId), booking]
        .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt))
    )
    setNotice(editor === 'new' ? 'Test drive confirmed.' : 'Booking updated.')
    setEditor(null)
  }

  async function cancel(bookingId) {
    if (!window.confirm(`Cancel test drive #${bookingId}?`)) return
    setCancelling(bookingId)
    setNotice('')
    setError('')
    try {
      await bookingRequest(`${bookingsUrl}/${bookingId}`, token, { method: 'DELETE' })
      setBookings(current => current.filter(item => item.bookingId !== bookingId))
      setNotice(`Booking #${bookingId} cancelled.`)
    } catch (err) {
      if (err.status === 401) setExpired(true)
      else setError(err.message)
    } finally {
      setCancelling(null)
    }
  }

  if (expired) return <SignInCard onSignIn={onSignIn} message="Your session expired. Sign in again." />

  return (
    <section className="drive-bookings" aria-label="Test drive bookings">
      <h2>Your test drives for this vehicle</h2>
      {notice && <p role="status">{notice}</p>}
      {error && (
        <div>
          <p role="alert">{error}</p>
          <button type="button" onClick={() => {
            setError('')
            setBookings(null)
            setEditor(null)
            setAttempt(value => value + 1)
          }}>Reload bookings</button>
        </div>
      )}
      {bookings === null && !error && <p role="status">Loading test drives…</p>}
      {bookings?.map(booking => (
        <article className="card drive-card" key={booking.bookingId}>
          <h3>{booking.type === 'AT_HOME' ? 'At-home test drive' : 'Virtual test drive'}</h3>
          <p><time dateTime={booking.startsAt}>{localDateTime.format(new Date(booking.startsAt))}</time>
            {' · '}Booking #{booking.bookingId}</p>
          {booking.address && <p>Visit address: {booking.address}</p>}
          <div className="drive-actions">
            <button type="button" disabled={editor !== null || cancelling !== null}
                    onClick={() => { setNotice(''); setError(''); setEditor(booking) }}>
              Edit booking
            </button>
            <button type="button" disabled={editor !== null || cancelling !== null}
                    onClick={() => cancel(booking.bookingId)}>
              {cancelling === booking.bookingId ? 'Cancelling…' : 'Cancel booking'}
            </button>
          </div>
        </article>
      ))}
      {bookings !== null && (editor === null ? (
        <button type="button" disabled={cancelling !== null}
                onClick={() => { setNotice(''); setError(''); setEditor('new') }}>
          Schedule a test drive
        </button>
      ) : (
        <BookingEditor booking={editor === 'new' ? null : editor} vehicleId={vehicleId}
                       token={token} onSaved={saved} onClose={() => setEditor(null)}
                       onExpired={() => setExpired(true)} />
      ))}
    </section>
  )
}

function SignInCard({ message, onSignIn }) {
  return (
    <section className="card drive-card">
      <h2>Test drive bookings</h2>
      <p>{message}</p>
      <button type="button" onClick={onSignIn}>Sign in</button>
    </section>
  )
}

export default function TestDriveBookingForm({ vehicleId, token, onSignIn }) {
  if (!token) return <SignInCard message="Sign in to book or manage a test drive." onSignIn={onSignIn} />
  return <CustomerBookings key={`${vehicleId}:${token}`} vehicleId={vehicleId} token={token} onSignIn={onSignIn} />
}

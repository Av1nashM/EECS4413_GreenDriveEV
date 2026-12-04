import { useState } from 'react'
import { API_BASE } from './apiConfig.js'

const localDateTime = new Intl.DateTimeFormat('en-CA', {
  dateStyle: 'medium',
  timeStyle: 'short',
})

export default function TestDriveBookingForm({ vehicleId, token, onSignIn }) {
  const [type, setType] = useState('VIRTUAL')
  const [busy, setBusy] = useState(false)
  const [expired, setExpired] = useState(false)
  const [error, setError] = useState('')
  const [booking, setBooking] = useState(null)

  async function schedule(event) {
    event.preventDefault()
    if (busy) return

    const form = new FormData(event.currentTarget)
    const start = new Date(form.get('startsAt'))
    const address = type === 'AT_HOME' ? form.get('address').trim() : null

    if (!Number.isFinite(start.getTime()) || start.getTime() <= Date.now()) {
      setError('Choose a future date and time.')
      return
    }

    if (type === 'AT_HOME' && !address) {
      setError('Enter the address for your at-home test drive.')
      return
    }

    setBusy(true)
    setError('')

    try {
      const response = await fetch(`${API_BASE}/v1/test-drives`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          vehicleId,
          type,
          startsAt: start.toISOString(),
          address,
        }),
      })

      if (response.status === 401) {
        setExpired(true)
        return
      }

      const body = await response.json().catch(() => null)

      if (response.status === 409) {
        setError('This vehicle is already booked at that time. Choose another start time.')
        return
      }
      if (!response.ok) {
        setError(body?.message || `Could not schedule the test drive (${response.status}).`)
        return
      }
      if (!body?.bookingId || !body.startsAt) {
        setError('The server response did not include a booking confirmation.')
        return
      }

      setBooking(body)
    } catch {
      setError('Could not confirm the booking. Check your connection.')
    } finally {
      setBusy(false)
    }
  }

  if (!token || expired) {
    return (
      <section>
        <h2>Schedule a test drive</h2>
        <p>{expired ? 'Your session expired. Sign in again.' : 'Sign in to book this vehicle.'}</p>
        <button type="button" onClick={onSignIn}>Sign in</button>
      </section>
    )
  }

  if (booking) {
    return (
      <section role="status">
        <h2>Test drive confirmed</h2>
        <p>Booking #{booking.bookingId}</p>
        <p>
          {booking.type === 'AT_HOME' ? 'At-home test drive' : 'Virtual test drive'}
          {' on '}
          <time dateTime={booking.startsAt}>
            {localDateTime.format(new Date(booking.startsAt))}
          </time>
          {' (your local time).'}
        </p>
        {booking.address && <p>Visit address: {booking.address}</p>}
      </section>
    )
  }

  return (
    <section>
      <h2>Schedule a test drive</h2>
      <form onSubmit={schedule} onChange={() => setError('')}>
        <fieldset disabled={busy}>
          <legend>Appointment details</legend>

          <p>
            <label>
              Test drive type{' '}
              <select value={type} onChange={event => setType(event.target.value)}>
                <option value="VIRTUAL">Virtual</option>
                <option value="AT_HOME">At home</option>
              </select>
            </label>
          </p>

          <p>
            <label>
              Start date and time ({localDateTime.resolvedOptions().timeZone}){' '}
              <input type="datetime-local" name="startsAt" required />
            </label>
          </p>

          {type === 'AT_HOME' && (
            <p>
              <label>
                Visit address{' '}
                <input
                  name="address"
                  autoComplete="street-address"
                  maxLength={300}
                  required
                />
              </label>
            </p>
          )}

          <button type="submit">
            {busy ? 'Booking…' : 'Book test drive'}
          </button>
        </fieldset>
      </form>
      {error && <p role="alert">{error}</p>}
    </section>
  )
}
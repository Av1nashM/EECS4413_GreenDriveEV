import { useState } from 'react'
import { API_BASE } from './apiConfig.js'

const priceCAD = new Intl.NumberFormat('en-CA', {
  style: 'currency',
  currency: 'CAD',
  currencyDisplay: 'code',
})

export default function RecommendationsPage({
  token,
  onBack,
  onSignIn,
  onViewVehicle,
}) {
  const [matches, setMatches] = useState(null)
  const [explanation, setExplanation] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [expired, setExpired] = useState(false)

  async function findMatches(event) {
    event.preventDefault()
    if (busy) return

    const form = new FormData(event.currentTarget)
    const preferences = {
      dailyCommuteKm: Number(form.get('dailyCommuteKm')),
      chargingHabit: form.get('chargingHabit'),
    }

    setBusy(true)
    setError('')
    setMatches(null)
    setExplanation(null)

    try {
      const response = await fetch(`${API_BASE}/v1/recommendations?explain=true`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify(preferences),
      })

      if (response.status === 401) {
        setExpired(true)
        return
      }

      const body = await response.json().catch(() => null)
      if (!response.ok) {
        throw new Error(body?.message || 'Could not load recommendations.')
      }
      if (!Array.isArray(body?.matches)) {
        throw new Error('The server returned an unexpected recommendation list.')
      }

      setMatches(body.matches)
      setExplanation(body.explanation ?? null)
    } catch (err) {
      setError(err.message || 'Could not reach the recommendation service.')
    } finally {
      setBusy(false)
    }
  }

  function clearPreviousResults() {
    setMatches(null)
    setExplanation(null)
    setError('')
  }

  return (
    <main>
      <button type="button" onClick={onBack}>Back to home</button>
      <h1>Personalized EV recommendations</h1>

      {!token || expired ? (
        <p>
          {expired
            ? 'Your session expired. Sign in again to find matches.'
            : 'Sign in to find vehicles for your commute.'}
          {' '}
          <button type="button" onClick={onSignIn}>Sign in</button>
        </p>
      ) : (
        <>
          <form onSubmit={findMatches} onChange={clearPreviousResults}>
            <fieldset disabled={busy}>
              <legend>Your driving habits</legend>

              <p>
                <label htmlFor="dailyCommuteKm">Daily round-trip commute (km) </label>
                <input
                  id="dailyCommuteKm"
                  name="dailyCommuteKm"
                  type="number"
                  min="0"
                  max="2147483647"
                  step="1"
                  placeholder="e.g. 40"
                  required
                />
              </p>

              <p>
                <label htmlFor="chargingHabit">How often do you charge? </label>
                <select id="chargingHabit" name="chargingHabit" defaultValue="DAILY">
                  <option value="DAILY">Every day</option>
                  <option value="EVERY_TWO_TO_THREE_DAYS">Every 2–3 days</option>
                  <option value="WEEKLY">Once a week</option>
                </select>
              </p>

              <button type="submit">
                {busy ? 'Finding matches…' : 'Find matching EVs'}
              </button>
            </fieldset>
          </form>

          {error && <p role="alert">{error}</p>}

          {matches !== null && (
            <section aria-labelledby="matches-heading">
              <h2 id="matches-heading">Your matches</h2>
              {matches.length === 0 ? (
                <p role="status">
                  No current listing with a known reference range covers that
                  distance between charges.
                </p>
              ) : (
                <>
                  <p role="status">
                    {matches.length} {matches.length === 1 ? 'match' : 'matches'},
                    {' '}lowest price first.
                  </p>
                  <p>
                    Reference ranges use standard-range model specifications.
                    Actual range varies with battery condition and driving conditions.
                  </p>
                  {explanation && (
                    <section aria-labelledby="recommendation-explanation">
                      <h3 id="recommendation-explanation">Why the first match fits</h3>
                      <p>{explanation}</p>
                    </section>
                  )}
                  <ul>
                    {matches.map(({ vehicle, referenceRangeKm, distanceBetweenChargesKm }) => (
                      <li key={vehicle.id}>
                        <h3>{vehicle.year} {vehicle.make} {vehicle.model}</h3>
                        <p>{priceCAD.format(vehicle.price)}</p>
                        <p>
                          Your driving between charges is {distanceBetweenChargesKm} km.
                          {' '}The model’s reference range is {referenceRangeKm} km.
                        </p>
                        <button type="button" onClick={() => onViewVehicle(vehicle.id)}>
                          View details
                        </button>
                      </li>
                    ))}
                  </ul>
                </>
              )}
            </section>
          )}
        </>
      )}
    </main>
  )
}
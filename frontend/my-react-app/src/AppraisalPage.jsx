import { useState } from 'react'
import { API_BASE } from './apiConfig.js'

const money = new Intl.NumberFormat('en-CA', {
  style: 'currency',
  currency: 'CAD',
  currencyDisplay: 'code',
})

const conditions = {
  EXCELLENT: 'Excellent',
  GOOD: 'Good',
  FAIR: 'Fair',
  POOR: 'Poor',
}

const accidentHistory = {
  NO_REPORTED_ACCIDENTS: 'No reported accidents',
  ACCIDENT_REPORTED: 'Accident reported',
  UNKNOWN: 'Unknown',
}

function AppraisalResult({ appraisal }) {
  const { appraisalId, createdAt, vehicle, calculation } = appraisal
  const { reference } = calculation

  return (
    <section aria-labelledby="estimate-heading">
      <h2 id="estimate-heading">Your non-binding estimate</h2>
      <p>
        <strong>{money.format(calculation.estimatedValueCad)}</strong>
        {' for your '}{vehicle.year} {vehicle.make} {vehicle.model}
      </p>
      <p>
        Appraisal #{appraisalId} · {new Date(createdAt).toLocaleDateString('en-CA')}
        <br />
        Use this ID to reopen your estimate.
      </p>

      <h3>How the estimate was calculated</h3>
      <p>
        Based on {reference.comparableCount} comparable catalogue listings
        with a median asking price of {money.format(reference.medianAskingPriceCad)}
        {' '}and median mileage of {reference.medianMileageKm.toLocaleString('en-CA')} km.
      </p>
      <ul>
        <li>
          Your mileage ({vehicle.mileageKm.toLocaleString('en-CA')} km):
          {' '}{calculation.mileageAdjustmentPercent}%
        </li>
        <li>
          Condition ({conditions[vehicle.condition]}):
          {' '}{calculation.conditionAdjustmentPercent}%
        </li>
        <li>
          Accident history ({accidentHistory[vehicle.accidentStatus]}):
          {' '}{calculation.accidentAdjustmentPercent}%
        </li>
      </ul>
      <p>Valuation rules: {calculation.rulesVersion}</p>
    </section>
  )
}

export default function AppraisalPage({ token, onBack, onSignIn }) {
  const [appraisal, setAppraisal] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [expired, setExpired] = useState(false)

  async function requestAppraisal(path, options = {}) {
    if (busy) return

    setBusy(true)
    setError('')
    setAppraisal(null)

    try {
      const response = await fetch(`${API_BASE}/v1/appraisals${path}`, {
        ...options,
        headers: {
          Authorization: `Bearer ${token}`,
          ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        },
      })

      if (response.status === 401) {
        setExpired(true)
        return
      }

      const body = await response.json().catch(() => null)
      if (!response.ok) {
        setError(body?.message || `Appraisal request failed (${response.status}).`)
        return
      }
      if (!body?.appraisalId || !body.vehicle || !body.calculation?.reference) {
        setError('The server returned an incomplete appraisal.')
        return
      }

      setAppraisal(body)
    } catch {
      setError('Could not reach the appraisal service. Check your connection.')
    } finally {
      setBusy(false)
    }
  }

  function createAppraisal(event) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)

    const vehicle = {
      make: fields.get('make').trim(),
      model: fields.get('model').trim(),
      year: Number(fields.get('year')),
      mileageKm: Number(fields.get('mileageKm')),
      condition: fields.get('condition'),
      accidentStatus: fields.get('accidentStatus'),
    }

    return requestAppraisal('', {
      method: 'POST',
      body: JSON.stringify(vehicle),
    })
  }

  function openAppraisal(event) {
    event.preventDefault()
    const id = new FormData(event.currentTarget).get('appraisalId').trim()
    return requestAppraisal(`/${encodeURIComponent(id)}`)
  }

  return (
    <main>
      <button type="button" onClick={onBack}>Back to home</button>
      <h1>Get my car appraised</h1>

      {!token || expired ? (
        <p>
          {expired ? 'Your session expired.' : 'Sign in to appraise your vehicle.'}
          {' '}<button type="button" onClick={onSignIn}>Sign in</button>
        </p>
      ) : (
        <>
          <form onSubmit={createAppraisal}>
            <fieldset disabled={busy}>
              <legend>Your vehicle</legend>
              <p><label>Make <input name="make" maxLength={100} required /></label></p>
              <p><label>Model <input name="model" maxLength={100} required /></label></p>
              <p>
                <label>
                  Model year <input name="year" type="number" min="1" max="9999" required />
                </label>
              </p>
              <p>
                <label>
                  Odometer (km){' '}
                  <input name="mileageKm" type="number" min="0" max="2147483647" required />
                </label>
              </p>
              <p>
                <label>
                  Physical condition{' '}
                  <select name="condition" defaultValue="" required>
                    <option value="" disabled>Select condition</option>
                    {Object.entries(conditions).map(([value, label]) => (
                      <option key={value} value={value}>{label}</option>
                    ))}
                  </select>
                </label>
              </p>
              <p>
                <label>
                  Accident history{' '}
                  <select name="accidentStatus" defaultValue="" required>
                    <option value="" disabled>Select history</option>
                    {Object.entries(accidentHistory).map(([value, label]) => (
                      <option key={value} value={value}>{label}</option>
                    ))}
                  </select>
                </label>
              </p>
              <button type="submit">Get estimate</button>
            </fieldset>
          </form>

          <form onSubmit={openAppraisal}>
            <fieldset disabled={busy}>
              <legend>Open a saved appraisal</legend>
              <label>
                Appraisal ID{' '}
                <input name="appraisalId" inputMode="numeric" pattern="[1-9][0-9]*" required />
              </label>{' '}
              <button type="submit">Open estimate</button>
            </fieldset>
          </form>

          {busy && <p role="status">Loading appraisal…</p>}
          {error && <p role="alert">{error}</p>}
          {appraisal && <AppraisalResult appraisal={appraisal} />}
        </>
      )}
    </main>
  )
}
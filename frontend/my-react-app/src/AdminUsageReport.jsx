import { useEffect, useState } from 'react'
import { adminGet } from './adminAPI.js'
import { EVENT_LABELS } from './adminLabels.js'

// YYYY-MM-DD in local time, `daysAgo` days before today.
function isoDay(daysAgo) {
  const date = new Date()
  date.setDate(date.getDate() - daysAgo)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

// PB27: website usage report.
export default function AdminUsageReport({ token }) {
  const [from, setFrom] = useState(() => isoDay(13))
  const [to, setTo] = useState(() => isoDay(0))
  const [refresh, setRefresh] = useState(0)
  const [state, setState] = useState({ report: null, error: '' })

  useEffect(() => {
    if (!from || !to) return
    const controller = new AbortController()
    adminGet(`/reports/usage?from=${from}&to=${to}`, token, controller.signal)
      .then((report) => setState({ report, error: '' }))
      .catch((error) => {
        if (error.name !== 'AbortError') setState({ report: null, error: error.message })
      })
    return () => controller.abort()
  }, [from, to, token, refresh])

  const { report, error } = state
  const types = Object.keys(EVENT_LABELS)

  return (
    <section>
      <h2>Website usage</h2>
      <p>
        <label htmlFor="usage-from">From </label>
        <input id="usage-from" type="date" value={from} onChange={(e) => setFrom(e.target.value)} />{' '}
        <label htmlFor="usage-to">To </label>
        <input id="usage-to" type="date" value={to} onChange={(e) => setTo(e.target.value)} />{' '}
        <button type="button" onClick={() => setRefresh((n) => n + 1)}>Refresh</button>
      </p>

      {error && <p role="alert">{error}</p>}
      {!report && !error && <p role="status">Loading...</p>}

      {report && (
        <>
          <p><small>Showing {report.from} to {report.to}.</small></p>
          <div className="stat-grid">
            {types.map((type) => (
              <div className="card stat" key={type}>
                <span>{EVENT_LABELS[type]}</span>
                <strong>{report.totals[type]}</strong>
              </div>
            ))}
          </div>

          <h3>Most viewed vehicles</h3>
          {report.mostViewed.length === 0 ? (
            <p>No vehicle views in this period.</p>
          ) : (
            <table>
              <thead>
                <tr><th scope="col">Vehicle</th><th scope="col">Views</th></tr>
              </thead>
              <tbody>
                {report.mostViewed.map((vehicle) => (
                  <tr key={vehicle.vehicleId}><td>{vehicle.name}</td><td>{vehicle.views}</td></tr>
                ))}
              </tbody>
            </table>
          )}

          <h3>Daily counts</h3>
          <table className="count-table">
            <thead>
              <tr>
                <th scope="col">Date</th>
                {types.map((type) => <th scope="col" key={type}>{EVENT_LABELS[type]}</th>)}
              </tr>
            </thead>
            <tbody>
              {[...report.daily].reverse().map((day) => (
                <tr key={day.date}>
                  <td>{day.date}</td>
                  {types.map((type) => <td key={type}>{day.counts[type]}</td>)}
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </section>
  )
}

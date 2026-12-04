import { useEffect, useState } from 'react'
import { adminGet } from './adminAPI.js'
import { EVENT_LABELS } from './adminLabels.js'

const POLL_MS = 5000

const TRENDS = { RISING: '▲ Rising', FLAT: '► Flat', FALLING: '▼ Falling' }

const ACCIDENTS = {
  NO_REPORTED_ACCIDENTS: 'None reported',
  ACCIDENT_REPORTED: 'Accident reported',
  UNKNOWN: 'Unknown',
}

// Fetches the dashboard, then again a few seconds after each answer arrives.
function usePolledDashboard(token) {
  const [state, setState] = useState({ data: null, error: '' })

  useEffect(() => {
    const controller = new AbortController()
    let timer

    const poll = async () => {
      try {
        const data = await adminGet('/dashboard', token, controller.signal)
        setState({ data, error: '' })
      } catch (error) {
        if (controller.signal.aborted) return
        // keep the last good numbers on screen
        setState((previous) => ({ data: previous.data, error: error.message }))
        if (error.status === 401 || error.status === 403) return
      }
      if (!controller.signal.aborted) timer = setTimeout(poll, POLL_MS)
    }

    poll()
    return () => {
      controller.abort()
      clearTimeout(timer)
    }
  }, [token])

  return state
}

function Stat({ label, value }) {
  return (
    <div className="card stat"><span>{label}</span><strong>{value}</strong></div>
  )
}

function Activity({ activity }) {
  return (
    <>
      <h2>Customer browsing: last {activity.windowMinutes} minutes</h2>
      <div className="stat-grid">
        <Stat label="Active visitors" value={activity.activeVisitors} />
        <Stat label="Vehicle views" value={activity.vehicleViews} />
        <Stat label="Catalogue visits" value={activity.catalogueVisits} />
        <Stat label="Added to cart" value={activity.addToCart} />
        <Stat label="Checkouts" value={activity.checkouts} />
      </div>
      {activity.recent.length === 0 ? (
        <p>No activity in the last {activity.windowMinutes} minutes.</p>
      ) : (
        <table>
          <caption>Latest activity</caption>
          <thead><tr><th scope="col">Time</th><th scope="col">Event</th><th scope="col">Vehicle</th></tr></thead>
          <tbody>
            {activity.recent.map((event, index) => (
              <tr key={`${event.at}-${index}`}>
                <td>{event.at.slice(11, 19)}</td>
                <td>{EVENT_LABELS[event.type]}</td>
                <td>{event.vehicle ?? '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </>
  )
}

function Funnel({ funnel }) {
  return (
    <>
      <h2>Conversion funnel: last {funnel.windowDays} days</h2>
      <ul className="funnel">
        {funnel.stages.map((stage) => (
          <li key={stage.name}>
            <span><strong>{stage.name}</strong>: {stage.visitors} visitors ({stage.percentOfViewers}%), {stage.events} events</span>
            <div className="bar"><div style={{ width: `${stage.percentOfViewers}%` }} /></div>
          </li>
        ))}
      </ul>
      <p><small>
        Visitor counts follow one browser through the stages: each stage only includes visitors who also
        reached the one before. Event counts include everyone.
      </small></p>
    </>
  )
}

function Demand({ demand }) {
  return (
    <>
      <h2>Demand forecast by model</h2>
      <p><small><strong>Method:</strong> {demand.method}</small></p>
      {demand.models.length === 0 ? (
        <p>No views or sales in the last 14 days.</p>
      ) : (
        <table className="count-table">
          <thead>
            <tr>
              <th scope="col">Model</th>
              <th scope="col">Views (last 7 / previous 7)</th>
              <th scope="col">Sold (last 7 / previous 7)</th>
              <th scope="col">Projected score</th>
              <th scope="col">Trend</th>
            </tr>
          </thead>
          <tbody>
            {demand.models.map((row) => (
              <tr key={row.model}>
                <td>{row.model}</td>
                <td>{row.viewsLast7} / {row.viewsPrevious7}</td>
                <td>{row.soldLast7} / {row.soldPrevious7}</td>
                <td>{row.projectedScore}</td>
                <td>{TRENDS[row.trend]}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </>
  )
}

function Battery({ battery }) {
  return (
    <>
      <h2>Estimated battery health: pre-owned inventory</h2>
      <p><small><strong>Formula:</strong> {battery.method}</small></p>
      {battery.vehicleCount === 0 ? (
        <p>No pre-owned vehicles in the inventory.</p>
      ) : (
        <>
          <div className="stat-grid">
            <Stat label="Pre-owned vehicles" value={battery.vehicleCount} />
            <Stat label="Estimated average health" value={`${battery.averageEstimate}%`} />
            <Stat label="Estimated good" value={battery.good} />
            <Stat label="Estimated fair" value={battery.fair} />
            <Stat label="Estimated watch" value={battery.watch} />
          </div>
          <table className="count-table">
            <caption>Lowest estimates first</caption>
            <thead>
              <tr>
                <th scope="col">Vehicle</th>
                <th scope="col">Age (years)</th>
                <th scope="col">Mileage (km)</th>
                <th scope="col">Accident history</th>
                <th scope="col">Estimated health</th>
              </tr>
            </thead>
            <tbody>
              {battery.vehicles.map((row) => (
                <tr key={row.vehicleId}>
                  <td>{row.name}</td>
                  <td>{row.ageYears}</td>
                  <td>{row.mileage.toLocaleString('en-CA')}</td>
                  <td>{ACCIDENTS[row.accidentStatus]}</td>
                  <td>{row.estimatedHealth}% (est.)</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </>
  )
}

// PB28: real-time dashboard.
export default function AdminDashboard({ token }) {
  const { data, error } = usePolledDashboard(token)

  return (
    <section>
      {error && <p role="alert">{error}</p>}
      {!data && !error && <p role="status">Loading...</p>}
      {data && (
        <>
          <p><small>
            Updates every {POLL_MS / 1000} seconds. Last update {data.generatedAt.slice(11, 19)} (server time).
          </small></p>
          <Activity activity={data.activity} />
          <Funnel funnel={data.funnel} />
          <Demand demand={data.demand} />
          <Battery battery={data.batteryHealth} />
        </>
      )}
    </section>
  )
}

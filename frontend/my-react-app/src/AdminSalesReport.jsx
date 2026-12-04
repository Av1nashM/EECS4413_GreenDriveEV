import { useEffect, useState } from 'react'
import { adminGet } from './adminAPI.js'

const money = new Intl.NumberFormat('en-CA', { style: 'currency', currency: 'CAD' })

function currentMonth() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

// PB26: monthly sales report.
export default function AdminSalesReport({ token }) {
  const [month, setMonth] = useState(currentMonth)
  const [state, setState] = useState({ month: '', report: null, error: '' })

  useEffect(() => {
    if (!month) return
    const controller = new AbortController()
    const [year, number] = month.split('-').map(Number)
    adminGet(`/reports/sales?year=${year}&month=${number}`, token, controller.signal)
      .then((report) => setState({ month, report, error: '' }))
      .catch((error) => {
        if (error.name !== 'AbortError') setState({ month, report: null, error: error.message })
      })
    return () => controller.abort()
  }, [month, token])

  const loading = Boolean(month) && state.month !== month
  const { report, error } = state

  return (
    <section>
      <h2>Monthly sales</h2>
      <p>
        <label htmlFor="sales-month">Month </label>
        <input id="sales-month" type="month" value={month} onChange={(e) => setMonth(e.target.value)} />
      </p>

      {!month && <p>Choose a month.</p>}
      {loading && <p role="status">Loading...</p>}
      {month && !loading && error && <p role="alert">{error}</p>}

      {month && !loading && report && (
        <>
          <div className="stat-grid">
            <div className="card stat"><span>Orders</span><strong>{report.orderCount}</strong></div>
            <div className="card stat"><span>Vehicles sold</span><strong>{report.vehiclesSold}</strong></div>
            <div className="card stat"><span>Revenue (before tax)</span><strong>{money.format(report.revenue)}</strong></div>
          </div>

          {report.vehicles.length === 0 ? (
            <p>No sales in this month.</p>
          ) : (
            <table>
              <caption>Sales by vehicle</caption>
              <thead>
                <tr><th scope="col">Vehicle</th><th scope="col">Quantity</th><th scope="col">Revenue</th></tr>
              </thead>
              <tbody>
                {report.vehicles.map((vehicle) => (
                  <tr key={`${vehicle.vehicleId}-${vehicle.name}`}>
                    <td>{vehicle.name}</td>
                    <td>{vehicle.quantity}</td>
                    <td>{money.format(vehicle.revenue)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}
    </section>
  )
}

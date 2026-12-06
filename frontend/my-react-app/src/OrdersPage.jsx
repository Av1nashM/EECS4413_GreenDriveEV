import { useEffect, useState } from 'react'
import { getOrders } from './checkoutAPI.js'
import { getReviews } from './reviewAPI.js'
import { StarDisplay } from './StarRating.jsx'

const money = (n) => Number(n).toLocaleString('en-CA', { style: 'currency', currency: 'CAD' })

const dateFmt = new Intl.DateTimeFormat('en-CA', { dateStyle: 'long', timeStyle: 'short' })
const formatDate = (iso) => (iso ? dateFmt.format(new Date(iso)) : '')

function parseConfig(json) {
  if (!json) return null
  try { return JSON.parse(json) } catch { return null }
}

/**
 * Order history: every order the signed-in customer has placed, with its items, totals and
 * delivery details, plus a link to write or edit a review for each vehicle bought.
 *   user            the logged-in user
 *   onBack          return home
 *   onSignIn        go to the sign-in page
 *   onViewVehicle   open a vehicle's page (where the review form lives)
 */
export default function OrdersPage({ user, onBack, onSignIn, onViewVehicle }) {
  const userId = user?.userId
  const [state, setState] = useState({ loading: true, orders: [], error: '' })
  const [myReviews, setMyReviews] = useState({}) // vehicleId -> the user's review (or null)

  useEffect(() => {
    if (!userId) return
    let cancelled = false
    getOrders(userId)
      .then(async (orders) => {
        if (cancelled) return
        setState({ loading: false, orders, error: '' })
        // Look up the customer's own rating/review for each distinct vehicle bought.
        const ids = [...new Set(orders.flatMap((o) => o.items.map((i) => i.vehicleId)))]
        const entries = await Promise.all(ids.map((id) =>
          getReviews(id, userId).then((d) => [id, d.myReview ?? null]).catch(() => [id, null])))
        if (!cancelled) setMyReviews(Object.fromEntries(entries))
      })
      .catch((e) => { if (!cancelled) setState({ loading: false, orders: [], error: e.message }) })
    return () => { cancelled = true }
  }, [userId])

  if (!userId) {
    return (
      <main className="orders">
        <button type="button" className="btn btn--link" onClick={onBack}>&larr; Back to home</button>
        <h1>My orders</h1>
        <p>Please sign in to see your orders.</p>
        <button type="button" className="btn btn--primary" onClick={onSignIn}>Sign in</button>
      </main>
    )
  }

  const { loading, orders, error } = state

  return (
    <main className="orders">
      <button type="button" className="btn btn--link" onClick={onBack}>&larr; Back to home</button>
      <h1>My orders</h1>

      {loading && <p role="status">Loading your orders...</p>}
      {error && <p role="alert" className="notice notice--error">{error}</p>}
      {!loading && !error && orders.length === 0 && (
        <p className="card">You have not placed any orders yet.</p>
      )}

      <ul className="orders__list">
        {orders.map((o) => (
          <li key={o.orderId} className="card order">
            <div className="order__head">
              <div>
                <strong>Order #{o.orderId}</strong>
                <span className="order__date">{formatDate(o.createdAt)}</span>
              </div>
              <span className="badge">{o.status === 'PAID' ? 'Paid' : o.status}</span>
            </div>

            <ul className="order__items">
              {o.items.map((i, idx) => {
                const cfg = parseConfig(i.customizationJson)
                const mine = myReviews[i.vehicleId]
                return (
                  <li key={`${i.vehicleId}-${idx}`}>
                    <div>
                      <strong>{i.vehicleName}</strong> &times; {i.quantity}
                      {cfg && (
                        <small className="order__cfg">
                          {[cfg.exterior, cfg.interior, cfg.wheels].filter(Boolean).join(' · ')}
                          {cfg.accessories?.length ? ` · ${cfg.accessories.join(', ')}` : ''}
                          {cfg.packages?.length ? ` · ${cfg.packages.join(', ')}` : ''}
                        </small>
                      )}
                      <div className="order__review">
                        {mine ? (
                          <>
                            <StarDisplay value={mine.rating} size="sm" />{' '}
                            <small>{mine.title ? `“${mine.title}”` : 'Rated, no written review yet'}</small>
                          </>
                        ) : (
                          <small>You have not reviewed this vehicle.</small>
                        )}{' '}
                        <button type="button" className="btn btn--link" onClick={() => onViewVehicle(i.vehicleId)}>
                          {mine?.title ? 'Edit your review' : 'Write a review'}
                        </button>
                      </div>
                    </div>
                    <span>{money(i.lineTotal)}</span>
                  </li>
                )
              })}
            </ul>

            <div className="order__foot">
              <div>
                <h2>Shipped to</h2>
                <p>
                  {o.shipping.fullName}<br />
                  {o.shipping.address1}{o.shipping.address2 ? `, ${o.shipping.address2}` : ''}<br />
                  {o.shipping.city}, {o.shipping.province} {o.shipping.postalCode}
                </p>
                {o.payment?.cardLast4 && (
                  <p><small>Paid with {o.payment.cardBrand} ending in {o.payment.cardLast4}</small></p>
                )}
              </div>
              <dl className="order__totals">
                <div><dt>Subtotal</dt><dd>{money(o.subtotal)}</dd></div>
                <div><dt>Tax ({(o.taxRate * 100).toFixed(2).replace(/\.?0+$/, '')}%)</dt><dd>{money(o.tax)}</dd></div>
                <div className="order__total"><dt>Total</dt><dd>{money(o.total)}</dd></div>
              </dl>
            </div>
          </li>
        ))}
      </ul>
    </main>
  )
}

import { useEffect, useState } from 'react'
import { StarDisplay, StarInput } from './StarRating.jsx'
import { deleteReview, getReviews, rateVehicle, saveReview } from './reviewAPI.js'

const TITLE_MAX = 120
const COMMENT_MIN = 10
const COMMENT_MAX = 2000
const LIST_MAX = 500

const dateFmt = new Intl.DateTimeFormat('en-CA', { year: 'numeric', month: 'long', day: 'numeric' })
const formatDate = (iso) => (iso ? dateFmt.format(new Date(iso)) : '')

// Verified owners rate these four things, 1-5 each, alongside the overall star rating.
const CATEGORIES = [
  ['winterRange', 'Real-world winter range', 'winterRangeAverage'],
  ['homeCharging', 'Home charging experience', 'homeChargingAverage'],
  ['softwareUpdates', 'Software updates', 'softwareUpdatesAverage'],
  ['satisfaction', 'Overall satisfaction', 'satisfactionAverage'],
]

const BLANK = {
  rating: 0, winterRange: 0, homeCharging: 0, softwareUpdates: 0, satisfaction: 0,
  title: '', comment: '', pros: '', cons: '', wouldRecommend: '',
}

function validate(f) {
  const e = {}
  if (!f.rating) e.rating = 'Choose 1 to 5 stars.'
  for (const [key, label] of CATEGORIES) if (!f[key]) e[key] = `Rate: ${label.toLowerCase()}.`
  const title = f.title.trim()
  if (title.length < 3 || title.length > TITLE_MAX) e.title = `Title must be 3 to ${TITLE_MAX} characters.`
  const comment = f.comment.trim()
  if (comment.length < COMMENT_MIN || comment.length > COMMENT_MAX)
    e.comment = `Review must be ${COMMENT_MIN} to ${COMMENT_MAX} characters.`
  if (f.pros.trim().length > LIST_MAX) e.pros = `Keep this under ${LIST_MAX} characters.`
  if (f.cons.trim().length > LIST_MAX) e.cons = `Keep this under ${LIST_MAX} characters.`
  return e
}

/**
 * Ratings (PB25) and structured reviews (PB24) for one vehicle.
 *   vehicleId  the vehicle being shown
 *   user       logged-in user ({ userId, ... }) or null; only signed-in verified owners can rate or review
 *   onLogin    go to the sign-in page
 */
export default function VehicleReviews({ vehicleId, user, onLogin }) {
  // Guest accounts can shop but not rate or review, so treat them like signed-out visitors here.
  const userId = user && !user.guest ? user.userId : undefined
  const [state, setState] = useState({ loading: true, data: null, error: '' })
  const [reloadKey, setReloadKey] = useState(0)
  const [editing, setEditing] = useState(false)
  const [form, setForm] = useState(BLANK)
  const [errors, setErrors] = useState({})
  const [notice, setNotice] = useState(null) // { text, isError }
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let cancelled = false
    getReviews(vehicleId, userId)
      .then((data) => { if (!cancelled) setState({ loading: false, data, error: '' }) })
      .catch((e) => { if (!cancelled) setState({ loading: false, data: null, error: e.message }) })
    return () => { cancelled = true }
  }, [vehicleId, userId, reloadKey])

  const reload = () => setReloadKey((k) => k + 1)
  const { data } = state
  const mine = data?.myReview
  const summary = data?.summary

  // PB25: one click on a star saves the rating.
  const handleRate = async (rating) => {
    setBusy(true)
    setNotice(null)
    try {
      await rateVehicle(vehicleId, userId, rating)
      setNotice({ text: 'Thanks! Your rating was saved.' })
      reload()
    } catch (e) {
      setNotice({ text: e.message, isError: true })
    } finally {
      setBusy(false)
    }
  }

  const openForm = () => {
    setErrors({})
    setNotice(null)
    setForm(
      mine
        ? {
            rating: mine.rating,
            winterRange: mine.winterRange ?? 0,
            homeCharging: mine.homeCharging ?? 0,
            softwareUpdates: mine.softwareUpdates ?? 0,
            satisfaction: mine.satisfaction ?? 0,
            title: mine.title ?? '',
            comment: mine.comment ?? '',
            pros: mine.pros ?? '',
            cons: mine.cons ?? '',
            wouldRecommend: mine.wouldRecommend == null ? '' : mine.wouldRecommend ? 'yes' : 'no',
          }
        : BLANK
    )
    setEditing(true)
  }

  const set = (name) => (e) => {
    setForm((f) => ({ ...f, [name]: e.target.value }))
    setErrors((er) => ({ ...er, [name]: undefined }))
  }

  // PB24: send the structured review.
  const handleSubmit = async (e) => {
    e.preventDefault()
    const found = validate(form)
    if (Object.keys(found).length) {
      setErrors(found)
      return
    }
    setBusy(true)
    setNotice(null)
    try {
      await saveReview(vehicleId, userId, {
        rating: form.rating,
        winterRange: form.winterRange,
        homeCharging: form.homeCharging,
        softwareUpdates: form.softwareUpdates,
        satisfaction: form.satisfaction,
        title: form.title,
        comment: form.comment,
        pros: form.pros,
        cons: form.cons,
        wouldRecommend: form.wouldRecommend === '' ? null : form.wouldRecommend === 'yes',
      })
      setEditing(false)
      setNotice({ text: mine?.title ? 'Your review was updated.' : 'Thank you! Your review was published.' })
      reload()
    } catch (err) {
      setErrors(err.fieldErrors || {})
      setNotice({ text: err.message, isError: true })
    } finally {
      setBusy(false)
    }
  }

  const handleDelete = async () => {
    if (!window.confirm('Delete your rating and review for this vehicle?')) return
    setBusy(true)
    try {
      await deleteReview(vehicleId, userId)
      setEditing(false)
      setNotice({ text: 'Your rating and review were removed.' })
      reload()
    } catch (err) {
      setNotice({ text: err.message, isError: true })
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="reviews card" aria-labelledby="reviews-heading">
      <h2 id="reviews-heading">Ratings &amp; reviews</h2>

      {state.loading && <p role="status">Loading reviews...</p>}
      {state.error && <p role="alert" className="notice notice--error">{state.error}</p>}

      {summary && (
        <div className="reviews__summary">
          <div className="reviews__score">
            <span className="reviews__average">{summary.count ? summary.average.toFixed(1) : '–'}</span>
            <StarDisplay value={summary.average} count={summary.count} size="lg" />
            <span className="reviews__count">
              {summary.count ? `${summary.count} rating${summary.count === 1 ? '' : 's'}` : 'No ratings yet'}
            </span>
            {summary.recommendPercent != null && (
              <span className="reviews__recommend">{summary.recommendPercent}% would recommend</span>
            )}
          </div>

          <ul className="reviews__bars" aria-label="Rating breakdown">
            {[5, 4, 3, 2, 1].map((n) => {
              const c = summary.distribution[String(n)] ?? 0
              const pct = summary.count ? (c / summary.count) * 100 : 0
              return (
                <li key={n}>
                  <span>{n} ★</span>
                  <span className="bar" aria-hidden="true"><span style={{ width: `${pct}%` }} /></span>
                  <span>{c}</span>
                </li>
              )
            })}
          </ul>

          {summary.count > 0 && CATEGORIES.some(([, , avg]) => summary[avg] != null) && (
            <ul className="reviews__cats" aria-label="Owner ratings by category">
              {CATEGORIES.map(([key, label, avg]) => summary[avg] != null && (
                <li key={key}>
                  <span>{label}</span>
                  <StarDisplay value={summary[avg]} size="sm" />
                  <strong>{summary[avg].toFixed(1)}</strong>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {notice && (
        <p role={notice.isError ? 'alert' : 'status'} className={`notice ${notice.isError ? 'notice--error' : 'notice--ok'}`}>
          {notice.text}
        </p>
      )}

      {/* Rate / review actions */}
      {!userId ? (
        <p className="reviews__cta">
          <button type="button" className="btn btn--primary" onClick={onLogin}>Sign in</button>{' '}
          to rate and review this vehicle.
        </p>
      ) : data && !data.canReview ? (
        <p className="reviews__cta notice notice--info">
          Only <strong>verified owners</strong> can rate or review a vehicle. Buy this vehicle with your
          account and you can share how it handles winter range, home charging and software updates.
        </p>
      ) : !data ? null : !editing ? (
        <div className="reviews__mine">
          <StarInput
            legend={mine ? 'Your rating' : 'Rate this vehicle'}
            value={mine?.rating ?? 0}
            onChange={handleRate}
            disabled={busy}
          />
          <div className="reviews__actions">
            <button type="button" className="btn btn--secondary" onClick={openForm} disabled={busy}>
              {mine?.title ? 'Edit your review' : 'Write a review'}
            </button>
            {mine && (
              <button type="button" className="btn btn--ghost" onClick={handleDelete} disabled={busy}>
                Delete my rating
              </button>
            )}
          </div>
        </div>
      ) : (
        <form className="review-form" onSubmit={handleSubmit} noValidate>
          <h3>{mine?.title ? 'Edit your review' : 'Write a review'}</h3>
          <p className="field__hint">Verified owner review: rate your experience with this vehicle.</p>

          <div className={`field${errors.rating ? ' field--error' : ''}`}>
            <StarInput legend="Overall rating" value={form.rating} onChange={(n) => { setForm((f) => ({ ...f, rating: n })); setErrors((er) => ({ ...er, rating: undefined })) }} />
            {errors.rating && <small className="field__error" role="alert">{errors.rating}</small>}
          </div>

          <div className="form-grid">
            {CATEGORIES.map(([key, label]) => (
              <div key={key} className={`field${errors[key] ? ' field--error' : ''}`}>
                <StarInput legend={label} value={form[key]}
                  onChange={(n) => { setForm((f) => ({ ...f, [key]: n })); setErrors((er) => ({ ...er, [key]: undefined })) }} />
                {errors[key] && <small className="field__error" role="alert">{errors[key]}</small>}
              </div>
            ))}
          </div>

          <div className={`field${errors.title ? ' field--error' : ''}`}>
            <label htmlFor="rv-title">Review title</label>
            <input id="rv-title" value={form.title} onChange={set('title')} maxLength={TITLE_MAX}
              aria-invalid={errors.title ? 'true' : undefined} placeholder="Sum it up in a few words" />
            {errors.title && <small className="field__error" role="alert">{errors.title}</small>}
          </div>

          <div className={`field${errors.comment ? ' field--error' : ''}`}>
            <label htmlFor="rv-comment">Your review</label>
            <textarea id="rv-comment" rows={5} value={form.comment} onChange={set('comment')} maxLength={COMMENT_MAX}
              aria-invalid={errors.comment ? 'true' : undefined}
              placeholder="How is the range, charging, comfort, and value?" />
            <small className="field__hint">{form.comment.trim().length}/{COMMENT_MAX}</small>
            {errors.comment && <small className="field__error" role="alert">{errors.comment}</small>}
          </div>

          <div className="form-grid">
            <div className={`field${errors.pros ? ' field--error' : ''}`}>
              <label htmlFor="rv-pros">Pros (optional)</label>
              <textarea id="rv-pros" rows={3} value={form.pros} onChange={set('pros')} maxLength={LIST_MAX} />
              {errors.pros && <small className="field__error" role="alert">{errors.pros}</small>}
            </div>
            <div className={`field${errors.cons ? ' field--error' : ''}`}>
              <label htmlFor="rv-cons">Cons (optional)</label>
              <textarea id="rv-cons" rows={3} value={form.cons} onChange={set('cons')} maxLength={LIST_MAX} />
              {errors.cons && <small className="field__error" role="alert">{errors.cons}</small>}
            </div>
          </div>

          <fieldset className="radio-row">
            <legend>Would you recommend this vehicle?</legend>
            {[['yes', 'Yes'], ['no', 'No'], ['', 'Not sure']].map(([v, label]) => (
              <label key={label}>
                <input type="radio" name="rv-recommend" checked={form.wouldRecommend === v}
                  onChange={() => setForm((f) => ({ ...f, wouldRecommend: v }))} />
                {label}
              </label>
            ))}
          </fieldset>

          <div className="reviews__actions">
            <button type="submit" className="btn btn--primary" disabled={busy}>
              {busy ? 'Saving...' : mine?.title ? 'Update review' : 'Publish review'}
            </button>
            <button type="button" className="btn btn--ghost" onClick={() => setEditing(false)} disabled={busy}>
              Cancel
            </button>
          </div>
        </form>
      )}

      {/* Written reviews */}
      {data && (
        data.reviews.length === 0 ? (
          <p className="reviews__empty">No written reviews yet. Be the first to share your experience.</p>
        ) : (
          <ul className="review-list">
            {data.reviews.map((r) => (
              <li key={r.id} className="review">
                <div className="review__head">
                  <StarDisplay value={r.rating} size="sm" />
                  <strong className="review__title">{r.title}</strong>
                </div>
                <p className="review__meta">
                  {r.author} · {formatDate(r.updatedAt || r.createdAt)}
                  {r.verifiedPurchase && <span className="badge">Verified owner</span>}
                  {r.wouldRecommend != null && (
                    <span className={`badge ${r.wouldRecommend ? 'badge--yes' : 'badge--no'}`}>
                      {r.wouldRecommend ? 'Recommends' : 'Does not recommend'}
                    </span>
                  )}
                </p>
                {CATEGORIES.some(([key]) => r[key]) && (
                  <ul className="review__cats">
                    {CATEGORIES.map(([key, label]) => r[key] ? (
                      <li key={key}><span>{label}</span> <StarDisplay value={r[key]} size="sm" /></li>
                    ) : null)}
                  </ul>
                )}
                <p className="review__body">{r.comment}</p>
                {(r.pros || r.cons) && (
                  <div className="review__procon">
                    {r.pros && <p><strong className="pro">Pros</strong> {r.pros}</p>}
                    {r.cons && <p><strong className="con">Cons</strong> {r.cons}</p>}
                  </div>
                )}
              </li>
            ))}
          </ul>
        )
      )}
    </section>
  )
}

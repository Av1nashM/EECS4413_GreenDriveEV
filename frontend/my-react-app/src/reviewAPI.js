// Thin wrapper around the review/rating endpoints (PB24 structured reviews, PB25 star ratings).
import { API_BASE } from './apiConfig.js'
import { ApiError } from './checkoutAPI.js'

async function request(path, options = {}) {
  let response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...options,
      headers: { 'Content-Type': 'application/json', ...options.headers },
    })
  } catch (cause) {
    throw new ApiError(
      'Could not reach the review service. Make sure the backend is running the latest code (restart it after adding the new Java files).',
      {},
      { cause }
    )
  }
  const body = await response.json().catch(() => null)
  if (!response.ok) {
    throw new ApiError(
      body?.error || body?.message || `Request failed (${response.status})`,
      body?.fieldErrors || {}
    )
  }
  return body
}

// { summary: {average,count,distribution,recommendPercent}, reviews: [...], myReview }
export const getReviews = (vehicleId, userId) =>
  request(`/vehicles/${vehicleId}/reviews${userId ? `?userId=${userId}` : ''}`)

// PB25: set or change the star rating (1-5).
export const rateVehicle = (vehicleId, userId, rating) =>
  request(`/vehicles/${vehicleId}/rating?userId=${userId}`, {
    method: 'PUT',
    body: JSON.stringify({ rating }),
  })

// PB24: write or edit a structured review.
export const saveReview = (vehicleId, userId, review) =>
  request(`/vehicles/${vehicleId}/review?userId=${userId}`, {
    method: 'PUT',
    body: JSON.stringify(review),
  })

export const deleteReview = (vehicleId, userId) =>
  request(`/vehicles/${vehicleId}/review?userId=${userId}`, { method: 'DELETE' })

// { [vehicleId]: { average, count } } for showing stars in lists.
export const getRatingSummaries = () => request('/ratings/summary')

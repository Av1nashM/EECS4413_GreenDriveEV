// Thin wrapper around the checkout/order endpoints (PB18 card, PB19 shipping, PB20 validation).
import { API_BASE } from './apiConfig.js'
import { addToCart, getCart, removeCartItem } from './cartAPI.js'

// Error that keeps the server's per-field messages so the form can show them next to each input.
export class ApiError extends Error {
  constructor(message, fieldErrors = {}, options, status = 0) {
    super(message, options)
    this.status = status
    this.name = 'ApiError'
    this.fieldErrors = fieldErrors
  }
}

async function request(path, options = {}) {
  let response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...options,
      headers: { 'Content-Type': 'application/json', ...options.headers },
    })
  } catch (cause) {
    throw new ApiError('Could not reach the server. Make sure the backend is running.', {}, { cause })
  }
  const body = await response.json().catch(() => null)
  if (!response.ok) {
    throw new ApiError(
      body?.error || body?.message || `Request failed (${response.status})`,
      body?.fieldErrors || {},
      undefined,
      response.status
    )
  }
  return body
}

// Guest checkout: creates a throw-away account + cart so a visitor can shop without registering.
// Resolves to { userId, name, email, guest: true }.
export const createGuest = () => request('/auth/guest', { method: 'POST' })

// UC P2: create an account with its default shipping and billing information.
// payload: { name, email, password, shipping, billing }. Resolves to { userId, name, email }.
export const createAccount = (payload) =>
  request('/accounts', { method: 'POST', body: JSON.stringify(payload) })

// The default shipping/billing saved with an account: { shipping, billing } (either may be null).
export const getProfile = (userId) => request(`/accounts/${userId}/profile`)

function parseConfiguration(json) {
  try {
    return json ? JSON.parse(json) : null
  } catch {
    return null
  }
}

// Moves everything in one user's cart into another's, e.g. a guest cart into the account the
// customer just signed in to or created, so nothing is lost when they pick an option at checkout.
export async function moveCart(fromUserId, toUserId) {
  if (!fromUserId || fromUserId === toUserId) return
  const cart = await getCart(fromUserId)
  for (const item of cart.items) {
    await addToCart(toUserId, item.vehicleId, item.quantity, parseConfiguration(item.customizationJson))
  }
  // Best effort: empty the old cart so the guest account holds nothing.
  await Promise.all(cart.items.map((i) => removeCartItem(fromUserId, i.itemId).catch(() => {})))
}

// POST the shipping + payment details; resolves to the placed order. The cart is emptied by the server.
// `email` is only needed for guests. A denied payment rejects with status 402.
// `billing` is null when it is the same as shipping.
export const placeOrder = (userId, shipping, billing, payment, email) =>
  request(`/checkout?userId=${userId}`, {
    method: 'POST',
    body: JSON.stringify({ shipping, billing, payment, email }),
  })

export const getOrders = (userId) => request(`/orders?userId=${userId}`)
export const getOrder = (userId, orderId) => request(`/orders/${orderId}?userId=${userId}`)

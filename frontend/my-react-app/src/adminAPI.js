import { API_BASE } from './apiConfig.js'

// GET an admin-only endpoint with the signed-in admin's token.
export async function adminGet(path, token, signal) {
  let response

  try {
    response = await fetch(`${API_BASE}/v1/admin${path}`, {
      signal,
      headers: { Authorization: `Bearer ${token}` },
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new Error('Could not reach the server. Please try again.', { cause: error })
  }

  const body = await response.json().catch(() => null)

  if (!response.ok || !body) {
    const failure = new Error(
      response.status === 401
        ? 'Your session expired. Please sign in again.'
        : body?.message || `Request failed (${response.status}).`
    )
    failure.status = response.status
    throw failure
  }

  return body
}

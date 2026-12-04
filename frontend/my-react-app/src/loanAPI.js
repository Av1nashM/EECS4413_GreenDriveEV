import { API_BASE } from './apiConfig.js'

// PB-11: ask the backend for the monthly payment and totals.
export async function estimateLoan(loan, signal) {
  let response

  try {
    response = await fetch(`${API_BASE}/v1/loans/estimate`, {
      method: 'POST',
      signal,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(loan),
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new Error('Could not reach the server. Please try again.', { cause: error })
  }

  const body = await response.json().catch(() => null)

  if (!response.ok || !body) {
    throw new Error(body?.message || `Could not calculate the loan (${response.status}).`)
  }

  return body
}

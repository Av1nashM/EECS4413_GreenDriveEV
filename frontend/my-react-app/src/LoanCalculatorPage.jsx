import { useState } from 'react'
import { estimateLoan } from './loanAPI.js'

const money = new Intl.NumberFormat('en-CA', { style: 'currency', currency: 'CAD' })

const TERMS = [24, 36, 48, 60, 72, 84, 96]

export default function LoanCalculatorPage({ initialPrice, backLabel, onBack }) {
  const [form, setForm] = useState({
    price: initialPrice ?? '',
    downPayment: '0',
    annualRate: '6.99',
    termMonths: '60',
  })
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const update = (name) => (event) => {
    setForm({ ...form, [name]: event.target.value })
    setResult(null) // an old result no longer matches the inputs
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setBusy(true)
    setError('')
    setResult(null)
    try {
      setResult(await estimateLoan({
        price: Number(form.price),
        downPayment: Number(form.downPayment),
        annualRate: Number(form.annualRate),
        termMonths: Number(form.termMonths),
      }))
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main>
      <p>
        <button type="button" onClick={onBack}>{backLabel}</button>
      </p>

      <h1>Loan calculator</h1>

      <form onSubmit={handleSubmit}>
        <fieldset disabled={busy}>
          <legend>Your loan</legend>
          <div className="form-grid">
            <label className="field">Vehicle price (CAD)
              <input type="number" min="0.01" max="10000000" step="0.01" required
                value={form.price} onChange={update('price')} />
            </label>
            <label className="field">Down payment (CAD)
              <input type="number" min="0" step="0.01" required
                value={form.downPayment} onChange={update('downPayment')} />
            </label>
            <label className="field">Annual interest rate (%)
              <input type="number" min="0" max="100" step="0.01" required
                value={form.annualRate} onChange={update('annualRate')} />
            </label>
            <label className="field">Term
              <select value={form.termMonths} onChange={update('termMonths')}>
                {TERMS.map((months) => (
                  <option key={months} value={months}>{months} months</option>
                ))}
              </select>
            </label>
          </div>
          <p>
            <button type="submit" className="btn--primary">
              {busy ? 'Calculating...' : 'Calculate'}
            </button>
          </p>
        </fieldset>
      </form>

      {error && <p role="alert">{error}</p>}

      {result && (
        <table className="spec-table">
          <caption>Estimate over {result.termMonths} months</caption>
          <tbody>
            <tr><th scope="row">Monthly payment</th><td><strong>{money.format(result.monthlyPayment)}</strong></td></tr>
            <tr><th scope="row">Amount borrowed</th><td>{money.format(result.loanAmount)}</td></tr>
            <tr><th scope="row">Total paid on the loan</th><td>{money.format(result.totalPaid)}</td></tr>
            <tr><th scope="row">Total interest</th><td>{money.format(result.totalInterest)}</td></tr>
          </tbody>
        </table>
      )}

      <p><small>Illustrative estimate before taxes and fees. Actual financing terms may vary.</small></p>
    </main>
  )
}

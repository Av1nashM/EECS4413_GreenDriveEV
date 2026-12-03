import { useState } from 'react'
import { API_BASE } from './apiConfig.js'

export default function ChatPage({ token, onBack, onSignIn }) {
  const [question, setQuestion] = useState('')
  const [messages, setMessages] = useState([])
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [expired, setExpired] = useState(false)

  async function ask(event) {
    event.preventDefault()
    const message = question.trim()
    if (!message || busy) return

    setBusy(true)
    setError('')

    try {
      const response = await fetch(`${API_BASE}/v1/chat`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({ message }),
      })

      if (response.status === 401) {
        setExpired(true)
        return
      }

      const body = await response.json().catch(() => null)
      if (!response.ok || !body?.response) {
        throw new Error(body?.message || 'Could not get a reply.')
      }

      setMessages(previous => [
        ...previous,
        { question: message, answer: body.response },
      ])
      setQuestion('')
    } catch (err) {
      setError(err.message || 'Could not reach the shopping assistant.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <main>
      <button type="button" onClick={onBack}>Back to home</button>
      <h1>Ask GreenDrive</h1>

      {!token || expired ? (
        <p>
          Sign in to ask about the EV catalogue.{' '}
          <button type="button" onClick={onSignIn}>Sign in</button>
        </p>
      ) : (
        <>
          <div aria-live="polite">
            {messages.map((turn, index) => (
              <section key={index}>
                <h2>{turn.question}</h2>
                <p style={{ whiteSpace: 'pre-wrap' }}>{turn.answer}</p>
              </section>
            ))}
          </div>

          <form onSubmit={ask}>
            <label htmlFor="chat-question">Your question</label>
            <textarea
              id="chat-question"
              value={question}
              onChange={event => setQuestion(event.target.value)}
              maxLength={1000}
              placeholder="Which SUVs in the catalogue cost under $50,000?"
              required
              disabled={busy}
            />
            <button disabled={busy || !question.trim()}>
              {busy ? 'Asking…' : 'Ask'}
            </button>
          </form>

          {error && <p role="alert">{error}</p>}
        </>
      )}
    </main>
  )
}
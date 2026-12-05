import { useEffect, useRef, useState } from 'react'
import { API_BASE } from './apiConfig.js'
import './styles/chat.css'

const transcriptLimit = 40
const historyLimit = 8

function validVehicle(link) {
  return Number.isSafeInteger(link?.id) && link.id > 0 && typeof link.label === 'string'
}

function readTranscript(key) {
  if (!key) return []
  try {
    const saved = JSON.parse(sessionStorage.getItem(key) || '[]')
    if (!Array.isArray(saved)) return []
    return saved.filter(turn =>
      typeof turn?.question === 'string' && typeof turn.answer === 'string' &&
      Array.isArray(turn.vehicles) && turn.vehicles.every(validVehicle)
    ).slice(-transcriptLimit)
  } catch {
    return []
  }
}

export default function ChatWidget({ token, userId, onSignIn, onViewVehicle }) {
  const storageKey = token && userId ? `greendrive.delphi.${userId}` : null
  const [open, setOpen] = useState(false)
  const [turns, setTurns] = useState(() => readTranscript(storageKey))
  const [draft, setDraft] = useState('')
  const [pending, setPending] = useState('')
  const [error, setError] = useState('')
  const [expired, setExpired] = useState(false)
  const launcher = useRef(null)
  const input = useRef(null)
  const closeButton = useRef(null)
  const transcript = useRef(null)
  const activeRequest = useRef(null)
  const followLatest = useRef(true)

  useEffect(() => () => activeRequest.current?.abort(), [])

  useEffect(() => {
    if (open) (input.current ?? closeButton.current)?.focus({ preventScroll: true })
  }, [open, expired])

  useEffect(() => {
    const log = transcript.current
    if (open && log && followLatest.current) log.scrollTop = log.scrollHeight
  }, [open, turns, pending])

  function close() {
    setOpen(false)
    launcher.current?.focus({ preventScroll: true })
  }

  async function send(event) {
    event.preventDefault()
    const question = draft.trim()
    if (!question || activeRequest.current) return
    const controller = new AbortController()
    activeRequest.current = controller
    followLatest.current = true
    setPending(question)
    setDraft('')
    setError('')
    try {
      const history = turns.slice(-historyLimit).map(turn => ({
        question: turn.question,
        answer: [turn.answer, ...turn.vehicles.map(vehicle => vehicle.label)].join('\n').slice(0, 4000),
      }))
      const response = await fetch(`${API_BASE}/v1/chat`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ message: question, history }),
        signal: controller.signal,
      })
      if (response.status === 401) {
        setExpired(true)
        return
      }
      const body = await response.json().catch(() => null)
      if (!response.ok || typeof body?.response !== 'string' || !body.response.trim()) {
        throw new Error(body?.message || 'Delphi could not answer. Please try again.')
      }
      if (controller.signal.aborted) return
      const vehicles = Array.isArray(body.vehicles) ? body.vehicles.filter(validVehicle) : []
      const next = [...turns, { question, answer: body.response, vehicles }].slice(-transcriptLimit)
      setTurns(next)
      if (storageKey) {
        try {
          sessionStorage.setItem(storageKey, JSON.stringify(next))
        } catch {
          // In-memory chat still works when browser storage is unavailable.
        }
      }
    } catch (err) {
      if (!controller.signal.aborted) {
        setDraft(question)
        setError(err.message || 'Could not reach Delphi.')
      }
    } finally {
      if (!controller.signal.aborted) setPending('')
      activeRequest.current = null
    }
  }

  return (
    <div className="delphi-widget">
      {open && (
        <section id="delphi-panel" className="delphi-panel" role="dialog" aria-labelledby="delphi-heading"
                 onKeyDown={event => { if (event.key === 'Escape') close() }}>
          <header className="delphi-header">
            <h2 id="delphi-heading">Ask Delphi</h2>
            <button ref={closeButton} type="button" aria-label="Close chat" onClick={close}>×</button>
          </header>
          {!token || expired ? (
            <div className="delphi-signin">
              <p>{expired ? 'Your session expired.' : 'Sign in to chat about the EV catalogue.'}</p>
              <button type="button" onClick={onSignIn}>Sign in</button>
            </div>
          ) : (
            <>
              <div ref={transcript} className="delphi-history" role="log" aria-live="polite"
                   aria-label="Conversation with Delphi" tabIndex={0}
                   onScroll={({ currentTarget: log }) => {
                     followLatest.current = log.scrollHeight - log.scrollTop - log.clientHeight < 32
                   }}>
                {!turns.length && !pending && <p>Ask about a vehicle, price, or mileage.</p>}
                {turns.map((turn, index) => (
                  <div key={index}>
                    <p className="delphi-message delphi-customer"><strong>You</strong>{turn.question}</p>
                    <div className="delphi-message delphi-assistant">
                      <strong>Delphi</strong>
                      <p>{turn.answer}</p>
                      {turn.vehicles.map(vehicle => (
                        <a key={vehicle.id} href={`?vehicle=${vehicle.id}`} onClick={event => {
                          if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return
                          event.preventDefault()
                          onViewVehicle(vehicle.id)
                        }}>{vehicle.label}</a>
                      ))}
                    </div>
                  </div>
                ))}
                {pending && (
                  <>
                    <p className="delphi-message delphi-customer"><strong>You</strong>{pending}</p>
                    <p>Delphi is replying…</p>
                  </>
                )}
              </div>
              <form className="delphi-composer" onSubmit={send}>
                {error && <p role="alert">{error}</p>}
                <input ref={input} aria-label="Message Delphi" placeholder="Ask about an EV…"
                       value={draft} onChange={event => setDraft(event.target.value)}
                       maxLength={1000} readOnly={Boolean(pending)} />
                <button type="submit" disabled={Boolean(pending) || !draft.trim()}>Send</button>
              </form>
            </>
          )}
        </section>
      )}
      <button ref={launcher} type="button" className="delphi-launcher"
              aria-label={open ? 'Close Delphi chat' : 'Open Delphi chat'}
              aria-expanded={open} aria-controls={open ? 'delphi-panel' : undefined}
              onClick={() => {
                if (open) close()
                else {
                  followLatest.current = true
                  setOpen(true)
                }
              }}>
        Chat With Delphi
      </button>
    </div>
  )
}

import { useEffect, useRef, useState } from 'react'
import { getCart, login } from './cartAPI.js'
import { createAccount, createGuest, getProfile, moveCart, placeOrder } from './checkoutAPI.js'
import {
  PROVINCES,
  cardBrand,
  formatCardNumber,
  formatExpiry,
  isValidEmail,
  parseExpiry,
  validateAccount,
  validatePayment,
  validateShipping,
} from './validation.js'

const money = (amount) =>
  Number(amount).toLocaleString('en-CA', { style: 'currency', currency: 'CAD' })

// Same table the server uses. Only for the on-screen estimate; the server computes the real tax.
const TAX_RATES = {
  ON: 0.13, NB: 0.15, NL: 0.15, NS: 0.15, PE: 0.15, AB: 0.05, NT: 0.05, NU: 0.05,
  YT: 0.05, BC: 0.12, MB: 0.12, SK: 0.11, QC: 0.14975,
}

const EMPTY_ADDRESS = {
  fullName: '', phone: '', address1: '', address2: '', city: '', province: 'ON', postalCode: '',
}
const EMPTY_PAYMENT = { cardholderName: '', cardNumber: '', expiry: '', cvv: '' }
const EMPTY_ACCOUNT = { accountName: '', accountEmail: '', accountPassword: '' }

// One labelled input with its error message wired up for screen readers.
function Field({ id, label, error, hint, children }) {
  return (
    <div className={`field${error ? ' field--error' : ''}`}>
      <label htmlFor={id}>{label}</label>
      {children}
      {hint && !error && <small id={`${id}-hint`} className="field__hint">{hint}</small>}
      {error && (
        <small id={`${id}-error`} className="field__error" role="alert">{error}</small>
      )}
    </div>
  )
}

// The address form used for both shipping and billing.
//   idPrefix  "" for shipping, "billing-" for billing (keeps element ids unique)
//   errors    errors for this address only, keyed by plain field name
function AddressFields({ idPrefix, section, values, onChange, errors, showPhone }) {
  const id = (name) => `${idPrefix}${name}`
  const props = (name) => ({
    id: id(name),
    value: values[name],
    onChange: onChange(name),
    'aria-invalid': errors[name] ? 'true' : undefined,
    'aria-describedby': errors[name] ? `${id(name)}-error` : undefined,
  })
  const ac = (token) => `${section} ${token}`
  return (
    <div className="form-grid">
      <Field id={id('fullName')} label="Full name" error={errors.fullName}>
        <input {...props('fullName')} autoComplete={ac('name')} maxLength={100} />
      </Field>
      {showPhone ? (
        <Field id={id('phone')} label="Phone" error={errors.phone}>
          <input {...props('phone')} type="tel" autoComplete={ac('tel')} maxLength={25} />
        </Field>
      ) : <div />}
      <Field id={id('address1')} label="Street address" error={errors.address1}>
        <input {...props('address1')} autoComplete={ac('address-line1')} maxLength={150} />
      </Field>
      <Field id={id('address2')} label="Apartment, suite (optional)" error={errors.address2}>
        <input {...props('address2')} autoComplete={ac('address-line2')} maxLength={150} />
      </Field>
      <Field id={id('city')} label="City" error={errors.city}>
        <input {...props('city')} autoComplete={ac('address-level2')} maxLength={80} />
      </Field>
      <Field id={id('province')} label="Province / territory" error={errors.province}>
        <select {...props('province')} autoComplete={ac('address-level1')}>
          {PROVINCES.map(([code, name]) => <option key={code} value={code}>{name}</option>)}
        </select>
      </Field>
      <Field id={id('postalCode')} label="Postal code" error={errors.postalCode}>
        <input {...props('postalCode')} autoComplete={ac('postal-code')} maxLength={7} placeholder="M3J 1P3" />
      </Field>
      <Field id={id('country')} label="Country">
        <input id={id('country')} value="Canada" readOnly aria-readonly="true" />
      </Field>
    </div>
  )
}

function AddressSummary({ title, a }) {
  return (
    <div className="verify__block">
      <h3>{title}</h3>
      {a.address1 || a.city ? (
        <address>
          {a.fullName}<br />
          {a.address1}{a.address2 ? `, ${a.address2}` : ''}<br />
          {a.city}{a.city ? ', ' : ''}{a.province} {a.postalCode}<br />
          Canada
        </address>
      ) : <p className="field__hint">Not entered yet.</p>}
    </div>
  )
}

const CHOICES = [
  ['signin', 'I have an account', 'Sign in with your email and password.'],
  ['create', 'Create an account', 'Save your details for faster checkouts.'],
  ['guest', 'Continue as guest', 'No account needed.'],
]

/**
 * Checkout view.
 *   UC P1  sign in with a password, create an account, or continue as a guest
 *   UC P2  new account: name, email, password and default shipping + billing information
 *   UC P3  verify shipping and billing information and enter the credit card
 *   UC P4  "Confirm order": the payment service approves or denies the payment
 *
 * Props: user (signed-in user, guest user or null), onBack, onSignIn, onAuthenticated(user),
 * onOrderPlaced(count), onContinue, onReview(vehicleId)
 */
export default function CheckoutPage({
  user, onBack, onSignIn, onAuthenticated, onOrderPlaced, onContinue, onReview,
}) {
  const userId = user?.userId
  const isGuest = Boolean(user?.guest)
  const signedIn = Boolean(user) && !isGuest

  // UC P1: the customer always picks how to check out. A signed-in customer starts on 'account'.
  const [choice, setChoice] = useState(null) // 'signin' | 'account' | 'create' | 'guest' | null
  const mode = choice ?? (signedIn ? 'account' : null)

  const [cart, setCart] = useState(null)
  const [loadError, setLoadError] = useState('')
  const [shipping, setShipping] = useState({ ...EMPTY_ADDRESS, fullName: signedIn ? user.name : '' })
  const [sameBilling, setSameBilling] = useState(true)
  const [billing, setBilling] = useState(EMPTY_ADDRESS)
  const [payment, setPayment] = useState(EMPTY_PAYMENT)
  const [account, setAccount] = useState(EMPTY_ACCOUNT)
  const [guestEmail, setGuestEmail] = useState('')
  const [signin, setSignin] = useState({ email: '', password: '' })
  const [showSigninPassword, setShowSigninPassword] = useState(false)
  const [showAccountPassword, setShowAccountPassword] = useState(false)
  const [authError, setAuthError] = useState('')
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [denied, setDenied] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [order, setOrder] = useState(null)
  const formRef = useRef(null)

  useEffect(() => {
    if (!userId) return
    let cancelled = false
    getCart(userId)
      .then((data) => { if (!cancelled) setCart(data) })
      .catch((e) => { if (!cancelled) setLoadError(e.message) })
    return () => { cancelled = true }
  }, [userId])

  // Signed-in customers get their saved default shipping and billing information pre-filled.
  useEffect(() => {
    if (!signedIn) return
    let cancelled = false
    getProfile(userId)
      .then((p) => {
        if (cancelled) return
        const pick = (a) => a && ({
          fullName: a.fullName ?? '', phone: a.phone ?? '', address1: a.address1 ?? '',
          address2: a.address2 ?? '', city: a.city ?? '', province: a.province ?? 'ON',
          postalCode: a.postalCode ?? '',
        })
        const s = pick(p.shipping)
        const b = pick(p.billing)
        if (s) setShipping(s)
        if (b && s && ['fullName', 'address1', 'address2', 'city', 'province', 'postalCode']
          .some((k) => b[k] !== s[k])) {
          setBilling(b)
          setSameBilling(false)
        }
      })
      .catch(() => { /* no saved defaults: the form just stays empty */ })
    return () => { cancelled = true }
  }, [signedIn, userId])

  const setField = (setter, key) => (name) => (e) => {
    setter((s) => ({ ...s, [name]: e.target.value }))
    setErrors((er) => ({ ...er, [key + name]: undefined }))
  }
  const setShip = setField(setShipping, '')
  const setBill = setField(setBilling, 'billing.')
  const setPay = (name, format = (v) => v) => (e) => {
    setPayment((p) => ({ ...p, [name]: format(e.target.value) }))
    setErrors((er) => ({ ...er, [name]: undefined }))
  }
  const setAcct = (name) => (e) => {
    setAccount((a) => ({ ...a, [name]: e.target.value }))
    setErrors((er) => ({ ...er, [name]: undefined }))
  }

  const stripBilling = (all) => Object.fromEntries(
    Object.entries(all).filter(([k]) => k.startsWith('billing.')).map(([k, v]) => [k.slice(8), v]))
  const shipErrors = Object.fromEntries(Object.entries(errors).filter(([k]) => !k.startsWith('billing.')))

  const brand = cardBrand(payment.cardNumber)
  const taxRate = TAX_RATES[shipping.province] ?? 0.13
  const focusFirstError = () =>
    requestAnimationFrame(() => formRef.current?.querySelector('[aria-invalid="true"]')?.focus())

  // Picking an option. A signed-in customer who chooses guest or a new account is switched to a
  // fresh guest session, and the cart moves with them.
  const pickChoice = async (value) => {
    setErrors({})
    setFormError('')
    setAuthError('')
    if (signedIn && value !== 'account') {
      setSubmitting(true)
      try {
        const g = await createGuest()
        await moveCart(userId, g.userId)
        setCart(null)
        setChoice(value)
        onAuthenticated(g)
      } catch (err) {
        setAuthError(err.message)
      } finally {
        setSubmitting(false)
      }
      return
    }
    setChoice(value)
  }

  // UC P1: sign in with email + password, keeping whatever is already in the (guest) cart.
  const handleSignIn = async (e) => {
    e.preventDefault()
    setAuthError('')
    if (!isValidEmail(signin.email) || !signin.password) {
      setAuthError('Enter your email and password.')
      return
    }
    setSubmitting(true)
    try {
      const found = await login(signin.email, signin.password)
      // Only move the cart when the account actually changes (never onto itself).
      if (found.userId !== userId) {
        await moveCart(userId, found.userId)
        setCart(null)
      }
      setSignin({ email: '', password: '' })
      setChoice('account') // signed in: close the sign-in form and show the checkout form
      onAuthenticated(found)
    } catch (err) {
      setAuthError(err.message)
    } finally {
      setSubmitting(false)
    }
  }

  // UC P3 + P4: verify details, then Confirm order.
  const handleSubmit = async (e) => {
    e.preventDefault()
    setFormError('')
    setDenied(false)

    const found = { ...validateShipping(shipping), ...validatePayment(payment) }
    if (!sameBilling) {
      for (const [k, v] of Object.entries(validateShipping(billing, false))) found[`billing.${k}`] = v
    }
    if (mode === 'create') Object.assign(found, validateAccount(account))
    if (mode === 'guest') {
      if (!guestEmail.trim()) found.email = 'Email is required.'
      else if (!isValidEmail(guestEmail)) found.email = 'Enter a valid email address.'
    }
    if (Object.keys(found).length > 0) {
      setErrors(found)
      setFormError('Please correct the highlighted fields.')
      focusFirstError()
      return
    }

    const shippingBody = { ...shipping, country: 'Canada' }
    const billingBody = sameBilling ? null : { ...billing, country: 'Canada' }
    const exp = parseExpiry(payment.expiry)

    setSubmitting(true)
    try {
      let orderUserId = userId

      // UC P2: the new account (with its default shipping/billing) is submitted first.
      if (mode === 'create') {
        const created = await createAccount({
          name: account.accountName,
          email: account.accountEmail,
          password: account.accountPassword,
          shipping: shippingBody,
          billing: billingBody,
        })
        await moveCart(userId, created.userId)
        orderUserId = created.userId
        onAuthenticated(created) // from here on the customer is signed in, even if payment is denied
      }

      const placed = await placeOrder(
        orderUserId,
        shippingBody,
        billingBody,
        {
          cardholderName: payment.cardholderName,
          cardNumber: payment.cardNumber,
          expiryMonth: exp.month,
          expiryYear: exp.year,
          cvv: payment.cvv,
        },
        mode === 'guest' ? guestEmail.trim() : undefined
      )
      // Drop the sensitive values from memory as soon as the order exists.
      setPayment(EMPTY_PAYMENT)
      setAccount(EMPTY_ACCOUNT)
      setOrder(placed)
      onOrderPlaced?.(0)
      window.scrollTo?.(0, 0)
    } catch (err) {
      setErrors({ ...(err.fieldErrors || {}) })
      // 402 = the payment service refused the card (UC P4). Nothing was charged and the cart is kept.
      if (err.status === 402) {
        setDenied(true)
        window.scrollTo?.(0, 0)
        return
      }
      setFormError(err.message)
      focusFirstError()
    } finally {
      setSubmitting(false)
    }
  }

  // ---------- confirmation ----------
  if (order) {
    const same = order.billing && order.shipping &&
      ['address1', 'address2', 'city', 'province', 'postalCode'].every((k) => (order.billing[k] ?? '') === (order.shipping[k] ?? ''))
    return (
      <main className="page checkout">
        <section className="confirmation card" aria-labelledby="confirm-heading">
          <div className="confirmation__badge" aria-hidden="true">✓</div>
          <h1 id="confirm-heading">{order.message || 'Order Successfully Completed.'}</h1>
          <p>
            Thank you! Order <strong>#{order.orderId}</strong> has been placed. A confirmation would be sent to{' '}
            <strong>{order.email || user.email}</strong>.
          </p>

          <div className="confirmation__grid">
            <div>
              <h2>Shipping to</h2>
              <address>
                {order.shipping.fullName}<br />
                {order.shipping.address1}{order.shipping.address2 ? `, ${order.shipping.address2}` : ''}<br />
                {order.shipping.city}, {order.shipping.province} {order.shipping.postalCode}<br />
                {order.shipping.country}
              </address>
            </div>
            <div>
              <h2>Payment</h2>
              <p>{order.payment.cardBrand} ending in <strong>{order.payment.cardLast4}</strong></p>
              {order.billing && (
                <p className="field__hint">
                  {same ? 'Billing address is the same as shipping.' : `Billed to ${order.billing.fullName}, ${order.billing.address1}, ${order.billing.city}.`}
                </p>
              )}
            </div>
          </div>

          <h2>Items</h2>
          <ul className="summary-list">
            {order.items.map((item, i) => (
              <li key={i}>
                <span>
                  {item.vehicleName} × {item.quantity}
                  {!isGuest && (
                    <button type="button" className="btn btn--link" onClick={() => onReview(item.vehicleId)}>
                      Rate &amp; review
                    </button>
                  )}
                </span>
                <span>{money(item.lineTotal)}</span>
              </li>
            ))}
          </ul>

          <dl className="totals">
            <div><dt>Subtotal</dt><dd>{money(order.subtotal)}</dd></div>
            <div><dt>Tax ({(order.taxRate * 100).toFixed(order.taxRate * 100 % 1 ? 3 : 0)}%)</dt><dd>{money(order.tax)}</dd></div>
            <div className="totals__grand"><dt>Total paid</dt><dd>{money(order.total)}</dd></div>
          </dl>

          <p>
            <button type="button" className="btn btn--primary" onClick={onContinue}>Continue shopping</button>
          </p>
        </section>
      </main>
    )
  }

  // ---------- nothing to check out ----------
  if (!user) {
    return (
      <main className="page checkout">
        <h1>Checkout</h1>
        <p>Your cart is empty. Add a vehicle to check out as a guest, or sign in to use your account.</p>
        <button type="button" className="btn btn--primary" onClick={onContinue}>Browse vehicles</button>{' '}
        <button type="button" onClick={onSignIn}>Sign in</button>
      </main>
    )
  }

  const empty = cart && cart.items.length === 0
  const showForms = mode === 'account' || mode === 'create' || mode === 'guest'

  return (
    <main className="page checkout">
      <p>
        <button type="button" className="btn btn--ghost" onClick={onBack}>← Back to cart</button>
      </p>
      <h1>Secure checkout</h1>

      {loadError && <p role="alert" className="notice notice--error">{loadError}</p>}
      {!cart && !loadError && <p role="status">Loading your cart...</p>}
      {empty && (
        <>
          <p>Your cart is empty.</p>
          <button type="button" className="btn btn--primary" onClick={onContinue}>Browse vehicles</button>
        </>
      )}

      {cart && !empty && (
        <div className="checkout__stack">
          <div className="checkout__forms">
            {/* UC P1 */}
            {(
              <fieldset className="card choice" disabled={submitting}>
                <legend>1. How would you like to check out?</legend>
                {authError && mode !== 'signin' && <p role="alert" className="notice notice--error">{authError}</p>}
                <div className="choice__options" role="radiogroup" aria-label="Checkout method">
                  {(signedIn
                    ? [['account', `Continue as ${user.name}`, `${user.email}. Your saved details are filled in.`], CHOICES[1], CHOICES[2]]
                    : CHOICES
                  ).map(([value, title, text]) => (
                    <label key={value} className={`choice__option${mode === value ? ' is-selected' : ''}`}>
                      <input type="radio" name="checkout-method" value={value} checked={mode === value}
                        onChange={() => pickChoice(value)} />
                      <span><strong>{title}</strong><small>{text}</small></span>
                    </label>
                  ))}
                </div>

                {mode === 'signin' && (
                  <form onSubmit={handleSignIn} noValidate className="choice__panel">
                    {authError && <p role="alert" className="notice notice--error">{authError}</p>}
                    <div className="form-grid">
                      <Field id="signin-email" label="Email">
                        <input id="signin-email" type="email" autoComplete="email" value={signin.email}
                          onChange={(e) => setSignin((s) => ({ ...s, email: e.target.value }))} />
                      </Field>
                      <Field id="signin-password" label="Password">
                        <input id="signin-password" type={showSigninPassword ? 'text' : 'password'} autoComplete="current-password"
                          autoCapitalize="none" spellCheck={false} value={signin.password}
                          onChange={(e) => setSignin((s) => ({ ...s, password: e.target.value }))} />
                      </Field>
                    </div>
                    <label className="check">
                      <input type="checkbox" checked={showSigninPassword}
                        onChange={(e) => setShowSigninPassword(e.target.checked)} />
                      Show password
                    </label>
                    <button type="submit" className="btn btn--primary" disabled={submitting}>
                      {submitting ? 'Signing in...' : 'Sign in and continue'}
                    </button>
                  </form>
                )}
              </fieldset>
            )}
          </div>

          {showForms && (
            <form ref={formRef} onSubmit={handleSubmit} noValidate autoComplete="on" className="checkout__layout checkout__layout--inner">
              <div className="checkout__forms">
                {denied && (
                  <p role="alert" className="notice notice--error notice--denied">
                    Credit Card Authorization Failed.
                    <small> Your card was not charged and your cart is unchanged. Please try again.</small>
                  </p>
                )}
                {formError && <p role="alert" className="notice notice--error">{formError}</p>}

                {/* UC P2: account details for a new account */}
                {mode === 'create' && (
                  <fieldset className="card">
                    <legend>Your new account</legend>
                    <p className="field__hint">The shipping and billing information below will be saved as your account defaults.</p>
                    <div className="form-grid">
                      <Field id="accountName" label="Account name" error={errors.accountName}>
                        <input id="accountName" value={account.accountName} onChange={setAcct('accountName')} autoComplete="name"
                          maxLength={100} aria-invalid={errors.accountName ? 'true' : undefined} />
                      </Field>
                      <Field id="accountEmail" label="Email" error={errors.accountEmail}>
                        <input id="accountEmail" type="email" value={account.accountEmail} onChange={setAcct('accountEmail')}
                          autoComplete="email" maxLength={254} aria-invalid={errors.accountEmail ? 'true' : undefined} />
                      </Field>
                      <Field id="accountPassword" label="Password" error={errors.accountPassword}
                        hint="At least 8 characters.">
                        <input id="accountPassword" type={showAccountPassword ? 'text' : 'password'} value={account.accountPassword}
                          onChange={setAcct('accountPassword')} autoCapitalize="none" spellCheck={false}
                          autoComplete="new-password" maxLength={72} aria-invalid={errors.accountPassword ? 'true' : undefined} />
                      </Field>
                    </div>
                    <label className="check">
                      <input type="checkbox" checked={showAccountPassword}
                        onChange={(e) => setShowAccountPassword(e.target.checked)} />
                      Show password
                    </label>
                  </fieldset>
                )}

                {mode === 'guest' && (
                  <fieldset className="card">
                    <legend>Guest contact</legend>
                    <Field id="email" label="Email for your order confirmation" error={errors.email}>
                      <input id="email" type="email" autoComplete="email" value={guestEmail} maxLength={254}
                        aria-invalid={errors.email ? 'true' : undefined}
                        onChange={(e) => { setGuestEmail(e.target.value); setErrors((er) => ({ ...er, email: undefined })) }} />
                    </Field>
                  </fieldset>
                )}

                {/* PB19 / UC P3: shipping */}
                <fieldset className="card">
                  <legend>2. Shipping information</legend>
                  <AddressFields idPrefix="" section="shipping" values={shipping} onChange={setShip}
                    errors={shipErrors} showPhone />
                </fieldset>

                {/* UC P3: billing */}
                <fieldset className="card">
                  <legend>3. Billing information</legend>
                  <label className="check">
                    <input type="checkbox" checked={sameBilling}
                      onChange={(e) => {
                        setSameBilling(e.target.checked)
                        if (!e.target.checked && !billing.address1) setBilling({ ...shipping, phone: '' })
                      }} />
                    Billing address is the same as shipping
                  </label>
                  {!sameBilling && (
                    <AddressFields idPrefix="billing-" section="billing" values={billing} onChange={setBill}
                      errors={stripBilling(errors)} showPhone={false} />
                  )}
                </fieldset>

                {/* PB18: card */}
                <fieldset className="card">
                  <legend>4. Payment details</legend>
                  <p className="lock-note">🔒 Your card details are sent over an encrypted connection. We never store your full card number or security code.</p>
                  <div className="form-grid">
                    <Field id="cardholderName" label="Name on card" error={errors.cardholderName}>
                      <input id="cardholderName" autoComplete="cc-name" value={payment.cardholderName} onChange={setPay('cardholderName')}
                        maxLength={100} aria-invalid={errors.cardholderName ? 'true' : undefined} />
                    </Field>
                    <Field id="cardNumber" label={`Card number${brand ? ` — ${brand}` : ''}`} error={errors.cardNumber}>
                      <input id="cardNumber" autoComplete="cc-number" inputMode="numeric" value={payment.cardNumber}
                        onChange={setPay('cardNumber', formatCardNumber)} maxLength={23} placeholder="1234 5678 9012 3456"
                        aria-invalid={errors.cardNumber ? 'true' : undefined} />
                    </Field>
                    <Field id="expiry" label="Expiry (MM/YY)" error={errors.expiry}>
                      <input id="expiry" autoComplete="cc-exp" inputMode="numeric" value={payment.expiry}
                        onChange={setPay('expiry', formatExpiry)} maxLength={5} placeholder="MM/YY"
                        aria-invalid={errors.expiry ? 'true' : undefined} />
                    </Field>
                    <Field id="cvv" label="Security code (CVV)" error={errors.cvv}>
                      <input id="cvv" autoComplete="cc-csc" inputMode="numeric" type="password" value={payment.cvv}
                        onChange={setPay('cvv', (v) => v.replace(/\D/g, '').slice(0, 4))} maxLength={4}
                        aria-invalid={errors.cvv ? 'true' : undefined} />
                    </Field>
                  </div>
                  <p className="field__hint">This is a demo store: no real payment is taken.</p>
                </fieldset>
              </div>

              <aside className="checkout__summary card" aria-labelledby="summary-heading">
                <h2 id="summary-heading">Order summary</h2>
                <ul className="summary-list">
                  {cart.items.map((item) => (
                    <li key={item.itemId}>
                      <span>{item.year} {item.make} {item.model} × {item.quantity}</span>
                      <span>{money(item.lineTotal)}</span>
                    </li>
                  ))}
                </ul>
                <dl className="totals">
                  <div><dt>Subtotal</dt><dd>{money(cart.subtotal)}</dd></div>
                  <div><dt>Estimated tax ({(taxRate * 100).toFixed(taxRate * 100 % 1 ? 3 : 0)}%)</dt><dd>{money(cart.subtotal * taxRate)}</dd></div>
                  <div className="totals__grand"><dt>Estimated total</dt><dd>{money(cart.subtotal * (1 + taxRate))}</dd></div>
                </dl>

                {/* UC P3: the customer verifies what they entered before confirming */}
                <div className="verify" aria-label="Verify your details">
                  <h3 className="verify__title">Please verify</h3>
                  <AddressSummary title="Shipping to" a={shipping} />
                  <AddressSummary title="Billing to" a={sameBilling ? shipping : billing} />
                  <div className="verify__block">
                    <h3>Paying with</h3>
                    <p>{brand ?? 'Card'} {payment.cardNumber ? `•••• ${payment.cardNumber.replace(/\D/g, '').slice(-4)}` : <span className="field__hint">not entered yet</span>}</p>
                  </div>
                </div>

                <button type="submit" className="btn btn--primary btn--block" disabled={submitting}>
                  {submitting ? 'Processing payment...' : 'Confirm order'}
                </button>
                <p className="field__hint">The final tax and total are confirmed by our server when you confirm the order.</p>
              </aside>
            </form>
          )}
        </div>
      )}
    </main>
  )
}

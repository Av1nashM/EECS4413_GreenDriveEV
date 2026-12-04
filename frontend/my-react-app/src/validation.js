// Client-side checks for the checkout form (PB20). They give instant feedback only;
// the server repeats every check and is the one that decides.

const PROVINCES = [
  ['AB', 'Alberta'], ['BC', 'British Columbia'], ['MB', 'Manitoba'], ['NB', 'New Brunswick'],
  ['NL', 'Newfoundland and Labrador'], ['NS', 'Nova Scotia'], ['NT', 'Northwest Territories'],
  ['NU', 'Nunavut'], ['ON', 'Ontario'], ['PE', 'Prince Edward Island'], ['QC', 'Quebec'],
  ['SK', 'Saskatchewan'], ['YT', 'Yukon'],
]
export { PROVINCES }

const POSTAL = /^[ABCEGHJ-NPRSTVXY]\d[ABCEGHJ-NPRSTV-Z] ?\d[ABCEGHJ-NPRSTV-Z]\d$/i
const NAME = /^[\p{L}][\p{L} .,'-]*$/u
const ADDRESS = /^[\p{L}\p{N} .,'#/&-]+$/u

export const digitsOnly = (value) => String(value ?? '').replace(/\D/g, '')

export function luhn(number) {
  let sum = 0
  let double = false
  for (let i = number.length - 1; i >= 0; i--) {
    let d = Number(number[i])
    if (double) {
      d *= 2
      if (d > 9) d -= 9
    }
    sum += d
    double = !double
  }
  return sum % 10 === 0
}

export function cardBrand(number) {
  const n = digitsOnly(number)
  if (/^4/.test(n)) return 'Visa'
  if (/^(5[1-5]|2(2[2-9][1-9]|2[3-9]\d|[3-6]\d\d|7[01]\d|720))/.test(n)) return 'Mastercard'
  if (/^3[47]/.test(n)) return 'American Express'
  if (/^(6011|65|64[4-9])/.test(n)) return 'Discover'
  return null
}

// Inserts spaces while typing: 4-4-4-4, or 4-6-5 for American Express.
export function formatCardNumber(value) {
  const n = digitsOnly(value).slice(0, 19)
  if (/^3[47]/.test(n)) {
    return [n.slice(0, 4), n.slice(4, 10), n.slice(10, 15)].filter(Boolean).join(' ')
  }
  return n.replace(/(.{4})/g, '$1 ').trim()
}

export function formatExpiry(value) {
  const n = digitsOnly(value).slice(0, 4)
  return n.length > 2 ? `${n.slice(0, 2)}/${n.slice(2)}` : n
}

// Returns { month, year } or null when the text isn't MM/YY.
export function parseExpiry(value) {
  const m = /^(\d{2})\/(\d{2})$/.exec(value.trim())
  if (!m) return null
  return { month: Number(m[1]), year: 2000 + Number(m[2]) }
}

const EMAIL = /^[^@\s<>]+@[^@\s<>]+\.[^@\s<>]{2,}$/
export const isValidEmail = (value) => EMAIL.test((value ?? '').trim())

// Account fields for "create an account" (UC P2).
export function validateAccount(a) {
  const e = {}
  const t = (v) => (v ?? '').trim()
  if (!t(a.accountName)) e.accountName = 'Account name is required.'
  else if (t(a.accountName).length > 100) e.accountName = 'Account name is too long.'
  if (!t(a.accountEmail)) e.accountEmail = 'Email is required.'
  else if (!isValidEmail(a.accountEmail)) e.accountEmail = 'Enter a valid email address.'
  if (!a.accountPassword || a.accountPassword.length < 8) e.accountPassword = 'Password must be at least 8 characters.'
  else if (a.accountPassword.length > 72) e.accountPassword = 'Password must be at most 72 characters.'
  return e
}

// requirePhone is false for billing addresses.
export function validateShipping(s, requirePhone = true) {
  const e = {}
  const t = (v) => (v ?? '').trim()
  if (!t(s.fullName)) e.fullName = 'Full name is required.'
  else if (!NAME.test(t(s.fullName))) e.fullName = 'Enter a valid full name.'

  const phoneDigits = digitsOnly(s.phone)
  if (!t(s.phone)) {
    if (requirePhone) e.phone = 'Phone number is required.'
  } else if (phoneDigits.length < 10 || phoneDigits.length > 15) e.phone = 'Enter a valid phone number (10 to 15 digits).'

  if (!t(s.address1)) e.address1 = 'Street address is required.'
  else if (!ADDRESS.test(t(s.address1))) e.address1 = 'Enter a valid street address.'
  if (t(s.address2) && !ADDRESS.test(t(s.address2))) e.address2 = 'Enter a valid apartment / unit.'

  if (!t(s.city)) e.city = 'City is required.'
  else if (!NAME.test(t(s.city))) e.city = 'Enter a valid city.'

  if (!s.province) e.province = 'Province is required.'

  if (!t(s.postalCode)) e.postalCode = 'Postal code is required.'
  else if (!POSTAL.test(t(s.postalCode))) e.postalCode = 'Enter a valid postal code, e.g. M3J 1P3.'
  return e
}

export function validatePayment(p, now = new Date()) {
  const e = {}
  const t = (v) => (v ?? '').trim()
  if (!t(p.cardholderName)) e.cardholderName = 'Name on card is required.'
  else if (!NAME.test(t(p.cardholderName))) e.cardholderName = 'Enter the name as shown on the card.'

  const number = digitsOnly(p.cardNumber)
  const brand = cardBrand(number)
  if (!number) e.cardNumber = 'Card number is required.'
  else if (number.length < 13 || number.length > 19) e.cardNumber = 'Card number must contain 13 to 19 digits.'
  else if (!brand) e.cardNumber = 'Only Visa, Mastercard, American Express and Discover are accepted.'
  else if (!luhn(number) || (brand === 'American Express' ? number.length !== 15 : number.length !== 16 && !(brand === 'Visa' && (number.length === 13 || number.length === 19))))
    e.cardNumber = 'That card number is not valid.'

  const exp = parseExpiry(p.expiry || '')
  if (!t(p.expiry)) e.expiry = 'Expiry date is required.'
  else if (!exp || exp.month < 1 || exp.month > 12) e.expiry = 'Enter the expiry as MM/YY.'
  else if (exp.year < now.getFullYear() || (exp.year === now.getFullYear() && exp.month < now.getMonth() + 1))
    e.expiry = 'This card has expired.'

  const need = brand === 'American Express' ? 4 : 3
  if (!t(p.cvv)) e.cvv = 'Security code is required.'
  else if (!/^\d+$/.test(t(p.cvv)) || t(p.cvv).length !== need) e.cvv = `Security code must be ${need} digits.`
  return e
}

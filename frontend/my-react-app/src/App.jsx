
import { useState, useEffect, useMemo } from 'react'
import LoginPage from './LoginPage.jsx';
import CartPage from './CartPage.jsx';
import { addToCart, getCart, logout } from './cartAPI.js';
import CatalogPage from './CatalogPage.jsx'
import { API_BASE } from './apiConfig.js'
import VehicleDetailsPage from './VehicleDetailsPage.jsx';
import RegisterPage from './RegisterPage.jsx';
import ChatWidget from './ChatPage.jsx';
import RecommendationsPage from './RecommendationsPage.jsx'
import AppraisalPage from './AppraisalPage.jsx'
import LoanCalculatorPage from './LoanCalculatorPage.jsx'
import AdminPage from './AdminPage.jsx'
import CheckoutPage from './CheckoutPage.jsx';
import OrdersPage from './OrdersPage.jsx';
import { createGuest } from './checkoutAPI.js';
import { StarDisplay } from './StarRating.jsx';
import { getRatingSummaries } from './reviewAPI.js';

// localStorage key where the logged-in user is remembered between page reloads.
const USER_KEY = 'greendrive.user'

function vehicleIdFromUrl() {
  const value = new URLSearchParams(window.location.search).get('vehicle')
  if (!value || !/^[1-9]\d*$/.test(value)) return null
  const id = Number(value)
  return Number.isSafeInteger(id) ? id : null
}

// Reads the saved user; returns null if nothing is saved or storage is unavailable.
function loadStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY))
  } catch {
    return null
  }
}

// Shuffles an array randomly for the home page
const shuffleArray = (array) => {
  return [...array].sort(() => Math.random() - 0.5);
};

function App() {
  const [price, setPrice] = useState(48990)
  const [downPayment, setDownPayment] = useState(5000)
  const [rate, setRate] = useState(6.99)
  const [term, setTerm] = useState(60)
  const [selectedVehicleId, setSelectedVehicleId] = useState(vehicleIdFromUrl)
  const [currentPage, setCurrentPage] = useState(selectedVehicleId === null ? 'home' : 'vehicleDetails')
  const [detailsBackPage, setDetailsBackPage] = useState('home')
  const [homeCategory, setHomeCategory] = useState('All');
  // PB-11: price carried over from a vehicle page; null when opened from the home page.
  const [loanPrice, setLoanPrice] = useState(null)

  // --- Cart / session state ---
  const [user, setUser] = useState(loadStoredUser)
  // Number shown on the navbar cart icon.
  const [cartCount, setCartCount] = useState(0)
  // Message shown under the vehicle card that was just added (or failed to add).
  const [cartNotice, setCartNotice] = useState(null) // { vehicleId, text, isError }
  // Vehicle whose "Add to cart" request is in flight (disables its button).
  const [addingVehicleId, setAddingVehicleId] = useState(null)

    const [vehicles, setVehicles] = useState([])
  const [loadingVehicles, setLoadingVehicles] = useState(true)
  const [vehicleError, setVehicleError] = useState('')

  useEffect(() => {
    const fetchVehicles = async () => {
      try {
        const response = await fetch(`${API_BASE}/vehicles`)

        if (!response.ok) {
          throw new Error(`Server returned ${response.status}`)
        }

        const data = await response.json()
        setVehicles(data)
      } catch (error) {
        setVehicleError(
          'Could not load vehicles. Make sure the backend and database are running.'
        )
        console.error('Error fetching vehicles:', error)
      } finally {
        setLoadingVehicles(false)
      }
    }

    fetchVehicles()
  }, [])

  // PB25: average star rating per vehicle, shown on the home page cards.
  const [ratings, setRatings] = useState({})
  useEffect(() => {
    getRatingSummaries().then(setRatings).catch(() => setRatings({}))
  }, [])

  const userId = user?.userId

  useEffect(() => {
    if (currentPage === 'vehicleDetails') return
    const url = new URL(window.location.href)
    if (url.searchParams.has('vehicle')) {
      url.searchParams.delete('vehicle')
      window.history.replaceState(window.history.state, '', url)
    }
  }, [currentPage])

  function openVehicleDetails(vehicleId) {
    setDetailsBackPage(currentPage === 'catalog' ? 'catalog' : 'home')
    setSelectedVehicleId(vehicleId)
    setCurrentPage('vehicleDetails')
  }

  // Keep the navbar badge in sync with the saved cart.
  useEffect(() => {
    if (!userId) return
    getCart(userId)
      .then((cart) => setCartCount(cart.itemCount))
      .catch(() => setCartCount(0))
  }, [userId])

  // Called by the login page: remember the user and return home.
  const handleLoggedIn = (loggedInUser) => {
    try {
      localStorage.setItem(USER_KEY, JSON.stringify(loggedInUser))
    } catch {
      // storage unavailable; session just won't persist across reloads
    }
    setUser(loggedInUser)
    setCurrentPage('home')
  }

  // Called by the checkout page after the customer signs in or creates an account there:
  // remember the user but stay on the checkout page.
  const handleAuthenticated = (authUser) => {
    try {
      localStorage.setItem(USER_KEY, JSON.stringify(authUser))
    } catch {
      // storage unavailable; session just won't persist across reloads
    }
    setUser(authUser)
  }

  const handleLogout = async () => {
    // Registered users have a token to revoke on the server; guest sessions do not.
    if (user?.token) {
      try {
        await logout(user.token)
      } catch {
        window.alert('Could not reach the sign-out service. Please try again.')
        return
      }
    }
    try {
      localStorage.removeItem(USER_KEY);
      sessionStorage.removeItem(`greendrive.delphi.${user?.userId}`)
    } catch {
      // ignore storage errors
    }
    setUser(null);
    setCartCount(0);
    setCurrentPage('home');
  }

  // PB-15: add a vehicle, optionally with customization.
  // Visitors who are not signed in get a guest account on their first add, so they can check out as a guest.
  const handleAddToCart = async (vehicle, configuration = null) => {
  setAddingVehicleId(vehicle.id)
  setCartNotice(null)

  try {
    let activeUserId = userId
    if (!activeUserId) {
      const guest = await createGuest()
      try {
        localStorage.setItem(USER_KEY, JSON.stringify(guest))
      } catch {
        // storage unavailable; the guest cart just won't survive a reload
      }
      setUser(guest)
      activeUserId = guest.userId
    }

    await addToCart(activeUserId, vehicle.id, 1, configuration)

    const cart = await getCart(activeUserId)
    setCartCount(cart.itemCount)

    setCartNotice({
      vehicleId: vehicle.id,
      text: 'Added to cart ✓',
    })

    return true
  } catch (error) {
    setCartNotice({
      vehicleId: vehicle.id,
      text: error.message,
      isError: true,
    })

    return false
  } finally {
    setAddingVehicleId(null)
  }
}

  // Three random vehicles in the chosen category. Memoised so the list does not
  // reshuffle every time something else on the page (e.g. the calculator) changes.
  const featuredVehicles = useMemo(
    () =>
      shuffleArray(
        vehicles.filter((v) => homeCategory === 'All' || v.bodyStyle === homeCategory)
      ).slice(0, 3),
    [vehicles, homeCategory]
  )

  const principal = Math.max(0, Number(price) - Number(downPayment))
  const monthlyRate = Number(rate) / 100 / 12

  const payment =
    Number(term) > 0
      ? monthlyRate === 0
        ? principal / Number(term)
        : (principal * monthlyRate) /
          (1 - Math.pow(1 + monthlyRate, -Number(term)))
      : 0

  const money = (amount) =>
    amount.toLocaleString('en-CA', {
      style: 'currency',
      currency: 'CAD',
      maximumFractionDigits: 0,
    })

  if (currentPage === 'login') {
    return (
      <LoginPage
        onBack={() => setCurrentPage('home')}
        onLoggedIn={handleLoggedIn}
        onGoToRegister={() => setCurrentPage('register')}
      />
    );
  }

  if (currentPage === 'register') {
    return (
      <RegisterPage
        onBack={() => setCurrentPage('home')}
        onGoToLogin={() => setCurrentPage('login')}
      />
    );
  }

  if (currentPage === 'cart') {
    return (
      <CartPage
        user={user}
        onBack={() => {
        setCartNotice(null)
        setCurrentPage('home')
      }}
        onSignIn={() => setCurrentPage('login')}
        onCartChange={setCartCount}
        onCheckout={() => setCurrentPage('checkout')}
      />
    );
  }

  if (currentPage === 'checkout') {
    return (
      <CheckoutPage
        user={user}
        onBack={() => setCurrentPage('cart')}
        onSignIn={() => setCurrentPage('login')}
        onAuthenticated={handleAuthenticated}
        onOrderPlaced={setCartCount}
        onContinue={() => setCurrentPage('home')}
        onReview={openVehicleDetails}
      />
    );
  }

  if (currentPage === 'orders') {
    return (
      <OrdersPage
        user={user}
        onBack={() => setCurrentPage('home')}
        onSignIn={() => setCurrentPage('login')}
        onViewVehicle={(vehicleId) => {
          openVehicleDetails(vehicleId)
          // Bring the reviews panel into view once the vehicle page has loaded.
          window.setTimeout(() => document.getElementById('reviews-heading')?.scrollIntoView({ behavior: 'smooth' }), 700)
        }}
      />
    )
  }

  if (currentPage === 'catalog' || currentPage === 'vehicleDetails') {
    const showingCatalog = currentPage === 'catalog'

    return (
      <>
        {(showingCatalog || detailsBackPage === 'catalog') && (
          <div hidden={!showingCatalog}>
            <CatalogPage
              onBack={() => setCurrentPage('home')}
              onViewCart={() => setCurrentPage('cart')}
              onViewVehicle={openVehicleDetails}
              onAddToCart={handleAddToCart}
              addingVehicleId={addingVehicleId}
              cartNotice={cartNotice}
            />
          </div>
        )}

        {!showingCatalog && (
          <VehicleDetailsPage
            key={selectedVehicleId}
            vehicleId={selectedVehicleId}
            user={user}
            backLabel={detailsBackPage === 'catalog' ? 'Back to Shop EVs' : 'Back to home'}
            onBack={() => setCurrentPage(detailsBackPage)}
            onLogin={() => setCurrentPage('login')}
            onLogout={handleLogout}
            onAddToCart={handleAddToCart}
            onEstimateLoan={(vehiclePrice) => {
              setLoanPrice(vehiclePrice)
              setCurrentPage('loan')
            }}
          />
        )}
      </>
    )
  }

  if (currentPage === 'loan') {
    return (
      <LoanCalculatorPage
        initialPrice={loanPrice}
        backLabel={loanPrice === null ? 'Back to home' : 'Back to vehicle'}
        onBack={() => setCurrentPage(loanPrice === null ? 'home' : 'vehicleDetails')}
      />
    )
  }

  if (currentPage === 'admin') {
    return (
      <AdminPage
        user={user}
        onBack={() => setCurrentPage('home')}
        onSignIn={() => setCurrentPage('login')}
      />
    )
  }

  if (currentPage === 'appraisal') {
    return (
      <AppraisalPage
        token={user?.token}
        onBack={() => setCurrentPage('home')}
        onSignIn={() => setCurrentPage('login')}
      />
    )
  }

  if (currentPage === 'recommendations') {
    return (
      <RecommendationsPage
        token={user?.token}
        onBack={() => setCurrentPage('home')}
        onSignIn={() => setCurrentPage('login')}
        onViewVehicle={openVehicleDetails}
      />
    )
  }

  return (
    <>
      <header className="site-header">
        <div className="home-header-row">
          <div>
            <h1>GreenDriveEV</h1>
            <p>Find your next electric drive.</p>
            {userId && !user.guest && user.name && (
              <p>Welcome back, {user.name.trim().split(/\s+/)[0]}!</p>
            )}
          </div>

        </div>

        <nav className="site-nav">
          <button type="button" onClick={() => setCurrentPage('catalog')}>
            Shop EVs
          </button>{' '}
          <button type="button" onClick={() => setCurrentPage('cart')}>
            Cart ({userId ? cartCount : 0})
          </button>{' '}
          <button type="button" onClick={() => setCurrentPage('recommendations')}>
            Find my EV
          </button>{' '}
          <button type="button" onClick={() => setCurrentPage('appraisal')}>
            Get my car appraised
          </button>{' '}
          <button
            type="button"
            onClick={() => {
              setLoanPrice(null)
              setCurrentPage('loan')
            }}
          >
            Loan calculator
          </button>{' '}
          {user?.role === 'ADMIN' && (
            <>
              <button type="button" onClick={() => setCurrentPage('admin')}>
                Admin
              </button>{' '}
            </>
          )}
          {userId && !user?.guest ? (
            <>
              <button type="button" onClick={() => setCurrentPage('orders')}>
                My orders
              </button>{' '}
              <button type="button" onClick={handleLogout}>
                Sign out
              </button>
            </>
          ) : (
            <>
              <button type="button" onClick={() => setCurrentPage('login')}>
                Sign in
              </button>{' '}
              <button type="button" onClick={() => setCurrentPage('register')}>
                Register
              </button>
            </>
          )}
        </nav>
        <hr />
      </header>

      <main>
        <section>
          <h2>Featured vehicles</h2>

          <p>
            <label htmlFor="homeCategory">Body style </label>
            <select
              id="homeCategory"
              value={homeCategory}
              onChange={(e) => setHomeCategory(e.target.value)}
            >
              {['All', 'SUV', 'Sedan', 'Hatchback', 'Truck'].map((category) => (
                <option key={category} value={category}>
                  {category}
                </option>
              ))}
            </select>{' '}
            <button type="button" onClick={() => setCurrentPage('catalog')}>
              View all vehicles
            </button>
          </p>

          {loadingVehicles ? (
            <p>Loading vehicles...</p>
          ) : vehicleError ? (
            <p role="alert">{vehicleError}</p>
          ) : featuredVehicles.length === 0 ? (
            <p>No vehicles found.</p>
          ) : (
            <ul className="vehicle-grid">
              {featuredVehicles.map((vehicle) => (
                <li key={vehicle.id}>
                  <img
                      src={vehicle.imageUrl}
                      alt={`${vehicle.year} ${vehicle.make} ${vehicle.model}`}
                      className="vehicle-card-image"
                      onError={(e) => {
                          e.currentTarget.style.display = 'none';
                      }}
                    style={{
                        width: '100%',
                        height: '200px',
                        objectFit: 'cover',
                        borderRadius: '8px',
                        display: 'block',
                        marginBottom: '12px'
                    }}
                  />
                  <h3>
                    {vehicle.year} {vehicle.make} {vehicle.model}
                  </h3>
                  <p>
                    {vehicle.bodyStyle || 'Electric vehicle'}
                    <br />
                    Price: {money(vehicle.price)}
                    <br />
                    Mileage: {Number(vehicle.mileage).toLocaleString('en-CA')} km
                  </p>
                  <p>
                    <StarDisplay value={ratings[vehicle.id]?.average ?? 0} count={ratings[vehicle.id]?.count ?? 0} size="sm" />{' '}
                    <small>{ratings[vehicle.id] ? `${ratings[vehicle.id].average.toFixed(1)} (${ratings[vehicle.id].count})` : 'No ratings yet'}</small>
                  </p>

                  <button
                    type="button"
                    onClick={() => openVehicleDetails(vehicle.id)}
                  >
                    View details
                  </button>{' '}
                  {/* PB-15: add this vehicle to the cart */}
                  <button
                    type="button"
                    disabled={addingVehicleId === vehicle.id}
                    onClick={() => handleAddToCart(vehicle)}
                  >
                    {addingVehicleId === vehicle.id ? 'Adding...' : 'Add to cart'}
                  </button>

                  {cartNotice?.vehicleId === vehicle.id && (
                    <p role={cartNotice.isError ? 'alert' : 'status'}>
                      {cartNotice.text}
                    </p>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>

        <hr />

        <section>
          <h2>Monthly payment calculator</h2>
          <p>Adjust the numbers to estimate a monthly payment.</p>

          <p>
            <label htmlFor="calcPrice">Vehicle price (CAD) </label>
            <input
              id="calcPrice"
              type="number"
              min="0"
              value={price}
              onChange={(e) => setPrice(Math.max(0, Number(e.target.value)))}
            />
          </p>

          <p>
            <label htmlFor="calcDown">Down payment (CAD) </label>
            <input
              id="calcDown"
              type="number"
              min="0"
              value={downPayment}
              onChange={(e) => setDownPayment(Math.max(0, Number(e.target.value)))}
            />
          </p>

          <p>
            <label htmlFor="calcRate">Interest rate (%) </label>
            <input
              id="calcRate"
              type="number"
              min="0"
              step="0.1"
              value={rate}
              onChange={(e) => setRate(Math.max(0, Number(e.target.value)))}
            />
          </p>

          <p>
            <label htmlFor="calcTerm">Loan term </label>
            <select
              id="calcTerm"
              value={term}
              onChange={(e) => setTerm(Number(e.target.value))}
            >
              <option value="36">36 months</option>
              <option value="48">48 months</option>
              <option value="60">60 months</option>
              <option value="72">72 months</option>
              <option value="84">84 months</option>
            </select>
          </p>

          <p>
            Estimated monthly payment: <strong>{money(payment)}</strong> CAD / month
            (before taxes and fees)
          </p>
          <p>
            <small>Illustrative estimate only. Actual financing terms may vary.</small>
          </p>
        </section>
      </main>

      <footer className="site-footer">
        <hr />
        <p>© 2026 GreenDriveEV. EECS4413-GroupC</p>
      </footer>
      <ChatWidget
        key={user?.token ?? 'guest'}
        token={user?.token}
        userId={userId}
        onSignIn={() => setCurrentPage('login')}
        onViewVehicle={openVehicleDetails}
      />
    </>
  )
}

export default App

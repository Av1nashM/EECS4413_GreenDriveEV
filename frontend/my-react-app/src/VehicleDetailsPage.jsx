import { useEffect, useState } from 'react';
import { API_BASE } from './apiConfig.js';
import VehicleCustomizer from './VehicleCustomizer.jsx';
import VehicleReviews from './VehicleReviews.jsx';
import TestDriveBookingForm from './TestDriveBookingForm.jsx';

const money = new Intl.NumberFormat('en-CA', {
  style: 'currency',
  currency: 'CAD',
});

const number = new Intl.NumberFormat('en-CA');

export default function VehicleDetailsPage({ vehicleId, user, backLabel, onBack, onLogin, onLogout, onAddToCart, onEstimateLoan }) {
  const [showBooking, setShowBooking] = useState(false);
  const [result, setResult] = useState({
    loading: true,
    vehicle: null,
    error: '',
  });

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    if (!vehicleId) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setResult({ loading: false, vehicle: null, error: 'No vehicle selected.' });
      return;
    }

    setResult({ loading: true, vehicle: null, error: '' });

    fetch(`${API_BASE}/vehicles/${encodeURIComponent(vehicleId)}`, { signal: controller.signal })
      .then(async (response) => {
        const data = await response.json().catch(() => null);

        if (!response.ok) {
          if (response.status === 404) throw new Error('Vehicle not found.');
          throw new Error(`Error ${response.status}: ${data?.message || ''}`);
        }
        return data;
      })
      .then((vehicle) => {
        if (active) {
          setResult({ loading: false, vehicle, error: '' });
        }
      })
      .catch((error) => {
        if (active && error.name !== 'AbortError') {
          // Show server errors as-is; anything else means we could not connect.
          const errorMsg = error.message.includes('Error') || error.message.includes('not found')
            ? error.message
            : 'Could not reach the server.';
          setResult({ loading: false, vehicle: null, error: errorMsg });
        }
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [vehicleId]);

  const signedIn = Boolean(user && !user.guest);

  const { loading, vehicle, error } = result;

  return (
    <main>
      <p>
        <button type="button" onClick={onBack}>
          {backLabel}
        </button>{' '}
        {signedIn ? (
          <button type="button" onClick={onLogout}>
            Sign out
          </button>
        ) : (
          <button type="button" onClick={onLogin}>
            Sign in
          </button>
        )}
      </p>

      <h1>Vehicle details</h1>

      {loading && <p role="status">Loading...</p>}
      {error && <p role="alert">{error}</p>}

      {vehicle && (
        <>
          <table className="spec-table">
            <tbody>
              <tr>
                <th scope="row">Make</th>
                <td>{vehicle.make || 'N/A'}</td>
              </tr>
              <tr>
                <th scope="row">Model</th>
                <td>{vehicle.model || 'N/A'}</td>
              </tr>
              <tr>
                <th scope="row">Year</th>
                <td>{vehicle.year || 'N/A'}</td>
              </tr>
              <tr>
                <th scope="row">Body style</th>
                <td>{vehicle.bodyStyle || 'N/A'}</td>
              </tr>
              <tr>
                <th scope="row">Price</th>
                <td>{money.format(vehicle.price)}</td>
              </tr>
              <tr>
                <th scope="row">Mileage</th>
                <td>{number.format(vehicle.mileage)} km</td>
              </tr>
            </tbody>
          </table>

          <p>
            <button type="button" onClick={() => onEstimateLoan(vehicle.price)}>
              Estimate loan payments
            </button>{' '}
            <button
              type="button"
              aria-expanded={showBooking}
              aria-controls="test-drive-panel"
              onClick={() => setShowBooking(open => !open)}
            >
              {showBooking ? 'Hide test drive bookings' : 'Test drive bookings'}
            </button>
          </p>

          <div id="test-drive-panel" hidden={!showBooking}>
            <TestDriveBookingForm vehicleId={vehicle.id} token={user?.token} onSignIn={onLogin} />
          </div>

          <h2>Vehicle history report</h2>
          <p>{vehicle.historyReport || vehicle.history || 'No history report on file.'}</p>
          <VehicleCustomizer vehicle={vehicle} onAddToCart={onAddToCart} />
          <VehicleReviews key={signedIn ? user.userId : 'anonymous'} vehicleId={vehicle.id ?? vehicleId} user={user} onLogin={onLogin} />
        </>
      )}
    </main>
  );
}

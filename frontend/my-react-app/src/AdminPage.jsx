import { useState } from 'react'
import AdminDashboard from './AdminDashboard.jsx'
import AdminSalesReport from './AdminSalesReport.jsx'
import AdminUsageReport from './AdminUsageReport.jsx'
import './styles/admin.css'

const TABS = [
  { id: 'dashboard', label: 'Live dashboard', View: AdminDashboard },
  { id: 'sales', label: 'Monthly sales', View: AdminSalesReport },
  { id: 'usage', label: 'Website usage', View: AdminUsageReport },
]

// Admin area (PB26-PB28). The backend enforces the ADMIN role; hiding the link is only for tidiness.
export default function AdminPage({ user, onBack, onSignIn }) {
  const [tab, setTab] = useState(TABS[0].id)
  const isAdmin = user?.role === 'ADMIN' && Boolean(user.token)
  const { View } = TABS.find((entry) => entry.id === tab)

  return (
    <main>
      <p>
        <button type="button" onClick={onBack}>Back to home</button>{' '}
        {isAdmin && <button type="button" onClick={onSignIn}>Sign in again</button>}
      </p>

      <h1>Admin</h1>

      {isAdmin ? (
        <>
          <nav aria-label="Admin reports" className="admin-tabs">
            {TABS.map((entry) => (
              <button
                key={entry.id}
                type="button"
                aria-current={entry.id === tab ? 'page' : undefined}
                onClick={() => setTab(entry.id)}
              >
                {entry.label}
              </button>
            ))}
          </nav>
          <View token={user.token} />
        </>
      ) : (
        <p>
          Sign in with an administrator account to see this page.{' '}
          <button type="button" onClick={onSignIn}>Sign in</button>
        </p>
      )}
    </main>
  )
}

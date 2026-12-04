// Admin area (PB26-PB28). The backend enforces the ADMIN role; hiding the link is only for tidiness.
export default function AdminPage({ user, onBack, onSignIn }) {
  const isAdmin = user?.role === 'ADMIN' && Boolean(user.token)

  return (
    <main>
      <p>
        <button type="button" onClick={onBack}>Back to home</button>
      </p>

      <h1>Admin</h1>

      {isAdmin ? (
        <p>Signed in as {user.email}.</p>
      ) : (
        <p>
          Sign in with an administrator account to see this page.{' '}
          <button type="button" onClick={onSignIn}>Sign in</button>
        </p>
      )}
    </main>
  )
}

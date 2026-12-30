/** Shared frame of the login and registration pages. */
export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <main className="auth-page">
      <section className="auth-brand" aria-hidden="true">
        <div className="brand-mark brand-mark-lg">Q</div>
        <h2>QUEUELESS</h2>
        <p>Take a token from anywhere. Watch your place in the queue. Arrive when it is your turn.</p>
        <ul>
          <li>Live queue position</li>
          <li>Estimated waiting time</li>
          <li>Cancel any time before you are called</li>
        </ul>
      </section>
      <section className="auth-card">
        <h1 data-testid="page-title">{title}</h1>
        <p className="muted">{subtitle}</p>
        {children}
        <p className="auth-footer">{footer}</p>
      </section>
    </main>
  );
}

import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <main className="container narrow" data-testid="not-found-page">
      <h1>Page not found</h1>
      <p className="muted">The address you opened does not exist.</p>
      <Link className="btn btn-primary" to="/">Go to the start page</Link>
    </main>
  );
}

import AppHeader from '../components/AppHeader.jsx';

/** Placeholder: the admin screens are built in Module 6. */
export default function AdminDashboard() {
  return (
    <>
      <AppHeader />
      <main className="container" data-testid="admin-dashboard">
        <div className="page-head">
          <h1 data-testid="page-title">Admin dashboard</h1>
        </div>
        <p className="empty-state" data-testid="admin-placeholder">
          You are logged in as an administrator. The queue management screens are not built yet.
        </p>
      </main>
    </>
  );
}

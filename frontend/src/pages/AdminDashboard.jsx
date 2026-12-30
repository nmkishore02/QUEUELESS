import { useCallback, useMemo, useState } from 'react';
import * as adminApi from '../api/admin.js';
import { errorMessage } from '../api/client.js';
import AdminTokenTable from '../components/AdminTokenTable.jsx';
import AppHeader from '../components/AppHeader.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import QueueCard from '../components/QueueCard.jsx';
import StatCard from '../components/StatCard.jsx';
import { useToast } from '../context/ToastContext.jsx';
import usePolling from '../hooks/usePolling.js';

const REFRESH_MS = 5000;

// What the "Show" filter sends to the API as status values.
const VIEWS = {
  ACTIVE: { label: 'Active (waiting and called)', statuses: ['WAITING', 'CALLED'] },
  WAITING: { label: 'Waiting', statuses: ['WAITING'] },
  CALLED: { label: 'Called', statuses: ['CALLED'] },
  COMPLETED: { label: 'Completed', statuses: ['COMPLETED'] },
  CANCELLED: { label: 'Cancelled', statuses: ['CANCELLED'] },
  NO_SHOW: { label: 'No show', statuses: ['NO_SHOW'] },
  ALL: { label: 'All of today', statuses: ['WAITING', 'CALLED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'] },
};

// Actions that end a customer's visit without serving them ask for confirmation.
const CONFIRM_TEXT = {
  CANCELLED: { title: 'Cancel this token?', confirm: 'Yes, cancel token', done: 'cancelled' },
  NO_SHOW: { title: 'Mark as no-show?', confirm: 'Yes, mark no-show', done: 'marked as no-show' },
};

function minutes(value) {
  return value === null || value === undefined ? '—' : `${value} min`;
}

export default function AdminDashboard() {
  const toast = useToast();

  const [stats, setStats] = useState(null);
  const [services, setServices] = useState([]);
  const [tokens, setTokens] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [offline, setOffline] = useState(false);
  const [serviceFilter, setServiceFilter] = useState('');
  const [view, setView] = useState('ACTIVE');
  const [busyServiceId, setBusyServiceId] = useState(null);
  const [busyTokenId, setBusyTokenId] = useState(null);
  const [pending, setPending] = useState(null);   // { token, status } awaiting confirmation

  const refresh = useCallback(async () => {
    try {
      const [statsData, serviceList, tokenList] = await Promise.all([
        adminApi.getStats(),
        adminApi.listAllServices(),
        adminApi.listTokens({ serviceId: serviceFilter || undefined, statuses: VIEWS[view].statuses }),
      ]);
      setStats(statsData);
      setServices(serviceList);
      setTokens(tokenList);
      setOffline(false);
    } catch (error) {
      if (error.response?.status !== 401) {
        setOffline(true);
      }
    } finally {
      setLoaded(true);
    }
  }, [serviceFilter, view]);

  // refresh changes when a filter changes, and usePolling always calls the
  // latest version; the effect below reloads immediately on a filter change.
  usePolling(refresh, REFRESH_MS);

  // One card per service: its details joined with today's counts.
  const queues = useMemo(() => {
    const counts = new Map((stats?.services ?? []).map((row) => [row.serviceId, row]));
    return services
      .map((service) => ({
        ...service,
        waiting: counts.get(service.id)?.waiting ?? 0,
        called: counts.get(service.id)?.called ?? 0,
      }))
      // Inactive services are shown only while they still have customers.
      .filter((queue) => queue.active || queue.waiting > 0 || queue.called > 0);
  }, [services, stats]);

  async function handleCallNext(queue) {
    setBusyServiceId(queue.id);
    try {
      const token = await adminApi.callNext(queue.id);
      toast.success(`Now calling ${token.tokenNumber} – ${token.customerName}`);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusyServiceId(null);
      await refresh();
    }
  }

  async function applyStatus(token, status) {
    setBusyTokenId(token.id);
    try {
      await adminApi.updateStatus(token.id, status);
      const done = status === 'COMPLETED' ? 'completed' : CONFIRM_TEXT[status].done;
      toast.success(`Token ${token.tokenNumber} ${done}`);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusyTokenId(null);
      setPending(null);
      await refresh();
    }
  }

  function handleAction(token, status) {
    if (CONFIRM_TEXT[status]) {
      setPending({ token, status });
    } else {
      applyStatus(token, status);
    }
  }

  function changeFilter(setter) {
    return (event) => {
      setter(event.target.value);
      setLoaded(false);
    };
  }

  return (
    <>
      <AppHeader />
      <main className="container" data-testid="admin-dashboard">
        <div className="page-head">
          <div>
            <h1 data-testid="page-title">Queue control</h1>
            <p className="muted">Today's queues. Updates every few seconds.</p>
          </div>
        </div>

        {offline && (
          <div className="banner banner-warning" role="alert" data-testid="offline-banner">
            Cannot reach the server. Showing the last known information — retrying automatically.
          </div>
        )}

        <section aria-labelledby="stats-heading">
          <h2 id="stats-heading">Today at a glance</h2>
          <div className="stat-grid" data-testid="stats">
            <StatCard label="Waiting" value={stats?.waiting ?? '—'} tone="warning" testId="stat-waiting" />
            <StatCard label="At counter" value={stats?.called ?? '—'} tone="success" testId="stat-called" />
            <StatCard label="Completed" value={stats?.completed ?? '—'} tone="primary" testId="stat-completed" />
            <StatCard label="Cancelled" value={stats?.cancelled ?? '—'} testId="stat-cancelled" />
            <StatCard label="No show" value={stats?.noShow ?? '—'} tone="danger" testId="stat-noshow" />
            <StatCard label="Total tokens" value={stats?.totalTokens ?? '—'} testId="stat-total" />
            <StatCard label="Average wait" value={minutes(stats?.averageWaitMinutes)} testId="stat-avg-wait" />
            <StatCard label="Average service" value={minutes(stats?.averageServiceMinutes)} testId="stat-avg-service" />
          </div>
        </section>

        <section aria-labelledby="queues-heading">
          <h2 id="queues-heading">Queues</h2>
          <div className="service-grid" data-testid="queue-list">
            {queues.map((queue) => (
              <QueueCard key={queue.id} queue={queue} busy={busyServiceId === queue.id} onCallNext={handleCallNext} />
            ))}
          </div>
        </section>

        <section aria-labelledby="tokens-heading">
          <div className="section-head">
            <h2 id="tokens-heading">Tokens</h2>
            <div className="filters">
              <label>
                <span>Service</span>
                <select value={serviceFilter} onChange={changeFilter(setServiceFilter)} data-testid="filter-service">
                  <option value="">All services</option>
                  {services.map((service) => (
                    <option key={service.id} value={service.id}>{service.name}</option>
                  ))}
                </select>
              </label>
              <label>
                <span>Show</span>
                <select value={view} onChange={changeFilter(setView)} data-testid="filter-status">
                  {Object.entries(VIEWS).map(([key, option]) => (
                    <option key={key} value={key}>{option.label}</option>
                  ))}
                </select>
              </label>
            </div>
          </div>
          {!loaded ? (
            <p className="empty-state" data-testid="admin-tokens-loading">Loading tokens…</p>
          ) : (
            <AdminTokenTable tokens={tokens} busyTokenId={busyTokenId} onAction={handleAction} />
          )}
        </section>
      </main>

      {pending && (
        <ConfirmDialog title={CONFIRM_TEXT[pending.status].title}
                       message={`Token ${pending.token.tokenNumber} – ${pending.token.customerName} (${pending.token.serviceName}). This cannot be undone.`}
                       confirmLabel={CONFIRM_TEXT[pending.status].confirm} cancelLabel="Go back"
                       busy={busyTokenId === pending.token.id}
                       onConfirm={() => applyStatus(pending.token, pending.status)}
                       onCancel={() => setPending(null)} />
      )}
    </>
  );
}

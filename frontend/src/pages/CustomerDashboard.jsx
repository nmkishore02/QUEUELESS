import { useCallback, useMemo, useRef, useState } from 'react';
import { errorMessage } from '../api/client.js';
import * as queueApi from '../api/queue.js';
import AppHeader from '../components/AppHeader.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import ServiceCard from '../components/ServiceCard.jsx';
import TokenHistory from '../components/TokenHistory.jsx';
import TokenTicket from '../components/TokenTicket.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import usePolling from '../hooks/usePolling.js';

const REFRESH_MS = 5000;
const ACTIVE = ['WAITING', 'CALLED'];

export default function CustomerDashboard() {
  const { user } = useAuth();
  const toast = useToast();

  const [services, setServices] = useState([]);
  const [tokens, setTokens] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [offline, setOffline] = useState(false);
  const [busyServiceId, setBusyServiceId] = useState(null);
  const [tokenToCancel, setTokenToCancel] = useState(null);
  const [cancelling, setCancelling] = useState(false);

  // Remembers each token's last seen status, to notice "you have been called".
  const lastStatuses = useRef(new Map());

  const refresh = useCallback(async () => {
    try {
      // Both requests run in parallel.
      const [serviceList, tokenList] = await Promise.all([queueApi.listServices(), queueApi.myTokens()]);
      for (const token of tokenList) {
        const before = lastStatuses.current.get(token.id);
        if (before === 'WAITING' && token.status === 'CALLED') {
          toast.success(`Token ${token.tokenNumber}: it is your turn. Please go to the counter.`);
        }
        if (before && ACTIVE.includes(before) && token.status === 'NO_SHOW') {
          toast.error(`Token ${token.tokenNumber} was marked as no-show.`);
        }
        lastStatuses.current.set(token.id, token.status);
      }
      setServices(serviceList);
      setTokens(tokenList);
      setOffline(false);
    } catch (error) {
      // A 401 is handled globally (session expired). Anything else: keep the
      // last data on screen and show a banner until the next poll succeeds.
      if (error.response?.status !== 401) {
        setOffline(true);
      }
    } finally {
      setLoaded(true);
    }
  }, [toast]);

  usePolling(refresh, REFRESH_MS);

  const activeTokens = useMemo(() => tokens.filter((token) => ACTIVE.includes(token.status)), [tokens]);
  const pastTokens = useMemo(() => tokens.filter((token) => !ACTIVE.includes(token.status)), [tokens]);
  const activeServiceIds = useMemo(() => new Set(activeTokens.map((token) => token.serviceId)), [activeTokens]);

  async function handleGetToken(service) {
    setBusyServiceId(service.id);
    try {
      const token = await queueApi.generateToken(service.id);
      toast.success(`Your token for ${service.name} is ${token.tokenNumber}`);
      await refresh();
    } catch (error) {
      toast.error(errorMessage(error));
      await refresh();
    } finally {
      setBusyServiceId(null);
    }
  }

  async function handleConfirmCancel() {
    setCancelling(true);
    try {
      await queueApi.cancelToken(tokenToCancel.id);
      toast.info(`Token ${tokenToCancel.tokenNumber} was cancelled`);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setCancelling(false);
      setTokenToCancel(null);
      await refresh();
    }
  }

  return (
    <>
      <AppHeader />
      <main className="container" data-testid="customer-dashboard">
        <div className="page-head">
          <div>
            <h1 data-testid="page-title">Hello, {user.fullName.split(' ')[0]}</h1>
            <p className="muted">Take a token and follow your place in the queue. Updates every few seconds.</p>
          </div>
        </div>

        {offline && (
          <div className="banner banner-warning" role="alert" data-testid="offline-banner">
            Cannot reach the server. Showing the last known information — retrying automatically.
          </div>
        )}

        <section aria-labelledby="active-heading">
          <h2 id="active-heading">Your active tokens</h2>
          {!loaded ? (
            <p className="empty-state" data-testid="tokens-loading">Loading your tokens…</p>
          ) : activeTokens.length === 0 ? (
            <p className="empty-state" data-testid="no-active-tokens">
              You have no active tokens. Choose a service below to join a queue.
            </p>
          ) : (
            <div className="ticket-list" data-testid="active-tokens">
              {activeTokens.map((token) => (
                <TokenTicket key={token.id} token={token} onCancel={setTokenToCancel} />
              ))}
            </div>
          )}
        </section>

        <section aria-labelledby="services-heading">
          <h2 id="services-heading">Available services</h2>
          {loaded && services.length === 0 ? (
            <p className="empty-state" data-testid="no-services">No services are available right now.</p>
          ) : (
            <div className="service-grid" data-testid="service-list">
              {services.map((service) => (
                <ServiceCard key={service.id} service={service}
                             hasActiveToken={activeServiceIds.has(service.id)}
                             busy={busyServiceId === service.id}
                             onGetToken={handleGetToken} />
              ))}
            </div>
          )}
        </section>

        <section aria-labelledby="history-heading">
          <h2 id="history-heading">Past tokens</h2>
          <TokenHistory tokens={pastTokens} />
        </section>
      </main>

      {tokenToCancel && (
        <ConfirmDialog title="Cancel this token?"
                       message={`You will lose your place in the ${tokenToCancel.serviceName} queue (token ${tokenToCancel.tokenNumber}).`}
                       confirmLabel="Yes, cancel token" busy={cancelling}
                       onConfirm={handleConfirmCancel} onCancel={() => setTokenToCancel(null)} />
      )}
    </>
  );
}

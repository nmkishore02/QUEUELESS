import StatusBadge from './StatusBadge.jsx';
import { formatTime } from '../utils/format.js';

/** Today's tokens with the actions the state machine allows for each status. */
export default function AdminTokenTable({ tokens, busyTokenId, onAction }) {
  if (tokens.length === 0) {
    return <p className="empty-state" data-testid="admin-no-tokens">No tokens match this view.</p>;
  }
  return (
    <div className="table-wrap">
      <table className="table" data-testid="admin-token-table">
        <thead>
          <tr>
            <th>Token</th>
            <th>Customer</th>
            <th>Service</th>
            <th>Taken at</th>
            <th>Status</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {tokens.map((token) => {
            const busy = busyTokenId === token.id;
            return (
              <tr key={token.id} className={token.status === 'CALLED' ? 'row-called' : ''}
                  data-testid="admin-token-row" data-token-number={token.tokenNumber} data-token-id={token.id}>
                <td className="mono" data-testid="row-token-number">{token.tokenNumber}</td>
                <td>
                  <div data-testid="row-customer-name">{token.customerName}</div>
                  <div className="muted small">{token.customerPhone ?? token.customerEmail}</div>
                </td>
                <td>{token.serviceName}</td>
                <td>{formatTime(token.createdAt)}</td>
                <td><StatusBadge status={token.status} /></td>
                <td>
                  <div className="row-actions">
                    {token.status === 'CALLED' && (
                      <>
                        <button type="button" className="btn btn-sm btn-success" disabled={busy}
                                data-testid="complete-btn" onClick={() => onAction(token, 'COMPLETED')}>
                          Complete
                        </button>
                        <button type="button" className="btn btn-sm btn-ghost" disabled={busy}
                                data-testid="noshow-btn" onClick={() => onAction(token, 'NO_SHOW')}>
                          No show
                        </button>
                      </>
                    )}
                    {(token.status === 'CALLED' || token.status === 'WAITING') && (
                      <button type="button" className="btn btn-sm btn-danger-outline" disabled={busy}
                              data-testid="cancel-btn" onClick={() => onAction(token, 'CANCELLED')}>
                        Cancel
                      </button>
                    )}
                    {token.status !== 'CALLED' && token.status !== 'WAITING' && <span className="muted">—</span>}
                  </div>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

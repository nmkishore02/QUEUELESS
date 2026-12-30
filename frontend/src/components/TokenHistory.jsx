import StatusBadge from './StatusBadge.jsx';
import { formatDate, formatTime } from '../utils/format.js';

/** Finished tokens: completed, cancelled or missed. */
export default function TokenHistory({ tokens }) {
  if (tokens.length === 0) {
    return <p className="empty-state" data-testid="history-empty">No past tokens yet.</p>;
  }
  return (
    <div className="table-wrap">
      <table className="table" data-testid="history-table">
        <thead>
          <tr>
            <th>Token</th>
            <th>Service</th>
            <th>Date</th>
            <th>Taken at</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>
          {tokens.map((token) => (
            <tr key={token.id} data-testid="history-row" data-token-number={token.tokenNumber}>
              <td className="mono">{token.tokenNumber}</td>
              <td>{token.serviceName}</td>
              <td>{formatDate(token.queueDate)}</td>
              <td>{formatTime(token.createdAt)}</td>
              <td><StatusBadge status={token.status} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

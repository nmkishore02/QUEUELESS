import StatusBadge from './StatusBadge.jsx';
import { formatTime, formatWait } from '../utils/format.js';

/** One active token, shown like a paper ticket with its live queue information. */
export default function TokenTicket({ token, onCancel }) {
  const called = token.status === 'CALLED';
  return (
    <article className={`ticket ${called ? 'ticket-called' : ''}`} data-testid="token-ticket"
             data-token-id={token.id} data-token-number={token.tokenNumber}>
      <div className="ticket-main">
        <p className="ticket-service" data-testid="token-service">{token.serviceName}</p>
        <p className="ticket-number" data-testid="token-number">{token.tokenNumber}</p>
        <StatusBadge status={token.status} />
      </div>
      <div className="ticket-info">
        {called ? (
          <p className="ticket-turn" data-testid="token-turn-message">
            It is your turn — please go to the counter now.
          </p>
        ) : (
          <dl className="ticket-facts">
            <div>
              <dt>Your position</dt>
              <dd data-testid="token-position">{token.position}</dd>
            </div>
            <div>
              <dt>People ahead</dt>
              <dd data-testid="token-ahead">{token.tokensAhead}</dd>
            </div>
            <div>
              <dt>Estimated wait</dt>
              <dd data-testid="token-wait">{formatWait(token.estimatedWaitMinutes)}</dd>
            </div>
          </dl>
        )}
        <div className="ticket-footer">
          <span className="muted">Taken at {formatTime(token.createdAt)}</span>
          {token.status === 'WAITING' && (
            <button type="button" className="btn btn-danger-outline" data-testid="cancel-token-btn"
                    onClick={() => onCancel(token)}>
              Cancel token
            </button>
          )}
        </div>
      </div>
    </article>
  );
}

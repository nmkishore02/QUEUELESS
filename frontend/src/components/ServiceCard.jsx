import { formatWait } from '../utils/format.js';

export default function ServiceCard({ service, hasActiveToken, busy, onGetToken }) {
  return (
    <article className="service-card" data-testid="service-card" data-service-code={service.code}>
      <div className="service-card-head">
        <span className="service-code">{service.code}</span>
        <h3 data-testid="service-name">{service.name}</h3>
      </div>
      <p className="muted service-description">{service.description}</p>
      <dl className="service-facts">
        <div>
          <dt>Waiting now</dt>
          <dd data-testid="service-waiting-count">{service.waitingCount}</dd>
        </div>
        <div>
          <dt>Estimated wait</dt>
          <dd data-testid="service-wait">{formatWait(service.estimatedWaitMinutes)}</dd>
        </div>
      </dl>
      <button type="button" className="btn btn-primary btn-block" disabled={hasActiveToken || busy}
              data-testid={`get-token-btn-${service.code}`} onClick={() => onGetToken(service)}>
        {hasActiveToken ? 'You have a token' : busy ? 'Getting token…' : 'Get token'}
      </button>
    </article>
  );
}

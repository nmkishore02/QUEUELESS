/** One service's queue with its "Call next" button. */
export default function QueueCard({ queue, busy, onCallNext }) {
  return (
    <article className={`queue-card ${queue.active ? '' : 'queue-card-inactive'}`} data-testid="queue-card"
             data-service-code={queue.code}>
      <div className="service-card-head">
        <span className="service-code">{queue.code}</span>
        <h3 data-testid="queue-name">{queue.name}</h3>
      </div>
      {!queue.active && <span className="badge badge-cancelled">Inactive</span>}
      <dl className="service-facts">
        <div>
          <dt>Waiting</dt>
          <dd data-testid="queue-waiting-count">{queue.waiting}</dd>
        </div>
        <div>
          <dt>At counter</dt>
          <dd data-testid="queue-called-count">{queue.called}</dd>
        </div>
      </dl>
      <button type="button" className="btn btn-primary btn-block" disabled={queue.waiting === 0 || busy}
              data-testid={`call-next-btn-${queue.code}`} onClick={() => onCallNext(queue)}>
        {busy ? 'Calling…' : queue.waiting === 0 ? 'No one waiting' : 'Call next'}
      </button>
    </article>
  );
}

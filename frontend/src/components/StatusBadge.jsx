import { STATUS_LABELS } from '../utils/format.js';

export default function StatusBadge({ status }) {
  return (
    <span className={`badge badge-${status.toLowerCase()}`} data-testid="token-status" data-status={status}>
      {STATUS_LABELS[status] ?? status}
    </span>
  );
}

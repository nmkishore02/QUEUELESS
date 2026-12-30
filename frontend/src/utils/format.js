export function formatTime(isoString) {
  if (!isoString) {
    return '—';
  }
  return new Date(isoString).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export function formatDate(isoDate) {
  if (!isoDate) {
    return '—';
  }
  return new Date(`${isoDate}T00:00:00`).toLocaleDateString([], { day: '2-digit', month: 'short', year: 'numeric' });
}

export function formatWait(minutes) {
  if (minutes === null || minutes === undefined) {
    return '—';
  }
  if (minutes === 0) {
    return 'No wait';
  }
  if (minutes < 60) {
    return `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest ? `${hours} h ${rest} min` : `${hours} h`;
}

export const STATUS_LABELS = {
  WAITING: 'Waiting',
  CALLED: 'Called',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
  NO_SHOW: 'No show',
};

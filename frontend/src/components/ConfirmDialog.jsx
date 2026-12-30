import { useEffect, useRef } from 'react';

/** A small modal asking the user to confirm a destructive action. */
export default function ConfirmDialog({ title, message, confirmLabel, cancelLabel = 'Keep it', busy, onConfirm, onCancel }) {
  const cancelButton = useRef(null);

  useEffect(() => {
    cancelButton.current?.focus();
    function onKeyDown(event) {
      if (event.key === 'Escape') {
        onCancel();
      }
    }
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [onCancel]);

  return (
    <div className="dialog-backdrop" data-testid="confirm-dialog">
      <div className="dialog" role="alertdialog" aria-modal="true" aria-labelledby="confirm-title">
        <h2 id="confirm-title">{title}</h2>
        <p data-testid="confirm-message">{message}</p>
        <div className="dialog-actions">
          <button type="button" className="btn btn-ghost" ref={cancelButton} disabled={busy}
                  data-testid="confirm-no" onClick={onCancel}>{cancelLabel}</button>
          <button type="button" className="btn btn-danger" disabled={busy}
                  data-testid="confirm-yes" onClick={onConfirm}>{busy ? 'Please wait…' : confirmLabel}</button>
        </div>
      </div>
    </div>
  );
}

import { useEffect, useRef, useState, type FormEvent } from 'react';
import type { Alert } from '../api/types';

const MAX_NOTE_LENGTH = 500;

interface Props {
  alert: Alert;
  onSubmit: (note: string) => void;
  onClose: () => void;
}

export function ResolveDialog({ alert, onSubmit, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const noteRef = useRef<HTMLTextAreaElement>(null);
  const [note, setNote] = useState('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  function submit(event: FormEvent) {
    event.preventDefault();
    const trimmed = note.trim();
    if (trimmed.length === 0 || trimmed.length > MAX_NOTE_LENGTH) {
      setError(`Enter a note of 1 to ${MAX_NOTE_LENGTH} characters.`);
      noteRef.current?.focus();
      return;
    }
    dialogRef.current?.close();
    onSubmit(trimmed);
  }

  return (
    <dialog ref={dialogRef} className="resolve-dialog" aria-labelledby="resolve-title" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <h2 id="resolve-title">Resolve alert {alert.alertId}</h2>
        <p>
          Asset {alert.assetId} in zone {alert.zoneId}. Resolving closes the alert and cannot be undone.
        </p>
        <label htmlFor="resolve-note">Resolution note (required)</label>
        <textarea
          id="resolve-note"
          ref={noteRef}
          rows={5}
          maxLength={MAX_NOTE_LENGTH}
          value={note}
          onChange={(event) => setNote(event.target.value)}
          aria-describedby="resolve-note-count resolve-note-error"
          aria-invalid={error !== null}
          required
        />
        <p id="resolve-note-count" className="muted">
          {note.length} of {MAX_NOTE_LENGTH} characters
        </p>
        <p id="resolve-note-error" className="error" role="alert">
          {error}
        </p>
        <div className="dialog-actions">
          <button type="button" onClick={() => dialogRef.current?.close()}>
            Cancel
          </button>
          <button type="submit" className="primary">
            Resolve alert
          </button>
        </div>
      </form>
    </dialog>
  );
}

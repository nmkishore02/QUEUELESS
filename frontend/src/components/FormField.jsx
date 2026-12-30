/** A labelled input with its validation message. testId names both for the automation suite. */
export default function FormField({ label, name, type = 'text', value, onChange, error, testId, hint,
  autoComplete, placeholder, optional = false }) {
  const errorId = `${name}-error`;
  return (
    <div className={`field ${error ? 'field-invalid' : ''}`}>
      <label htmlFor={name}>
        {label} {optional && <span className="field-optional">(optional)</span>}
      </label>
      <input id={name} name={name} type={type} value={value} onChange={onChange}
             autoComplete={autoComplete} placeholder={placeholder}
             aria-invalid={Boolean(error)} aria-describedby={error ? errorId : undefined}
             data-testid={testId} />
      {hint && !error && <p className="field-hint">{hint}</p>}
      {error && <p className="field-error" id={errorId} role="alert" data-testid={`${testId}-error`}>{error}</p>}
    </div>
  );
}

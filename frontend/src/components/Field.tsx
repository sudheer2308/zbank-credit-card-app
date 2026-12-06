import { ReactNode } from 'react';

export function Field({ label, name, error, hint, children }: {
  label: string; name: string; error?: string; hint?: string; children: ReactNode;
}) {
  return (
    <div className="field">
      <label htmlFor={name}>{label}</label>
      {children}
      {hint && !error && <p className="hint">{hint}</p>}
      {error && <p className="error" role="alert" id={`${name}-error`}>{error}</p>}
    </div>
  );
}

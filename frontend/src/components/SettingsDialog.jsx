import { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import { DEFAULT_SETTINGS, SETTING_FIELDS } from '../utils/settings';

/** Dialog for the configurable maintainability thresholds. */
function SettingsDialog({ open, settings, onSave, onClose }) {
  const [values, setValues] = useState({});

  // Start from the saved settings every time the dialog opens
  useEffect(() => {
    if (open) {
      const initial = {};
      for (const field of SETTING_FIELDS) initial[field.name] = String(settings[field.name]);
      setValues(initial);
    }
  }, [open, settings]);

  useEffect(() => {
    if (!open) return undefined;
    const closeOnEscape = (event) => { if (event.key === 'Escape') onClose(); };
    window.addEventListener('keydown', closeOnEscape, true);
    return () => window.removeEventListener('keydown', closeOnEscape, true);
  }, [open, onClose]);

  if (!open) return null;

  // Returns an error message for a field, or null if the value is valid
  function validate(field) {
    const text = values[field.name] ?? '';
    const number = Number(text);
    if (text.trim() === '' || !Number.isInteger(number)) return 'Enter a whole number.';
    if (number < field.min || number > field.max) return `Must be between ${field.min} and ${field.max}.`;
    return null;
  }

  const errors = {};
  for (const field of SETTING_FIELDS) errors[field.name] = validate(field);
  const hasErrors = Object.values(errors).some(Boolean);

  function handleSubmit(event) {
    event.preventDefault();
    if (hasErrors) return;
    const saved = {};
    for (const field of SETTING_FIELDS) saved[field.name] = Number(values[field.name]);
    onSave(saved);
  }

  function resetToDefaults() {
    const defaults = {};
    for (const field of SETTING_FIELDS) defaults[field.name] = String(DEFAULT_SETTINGS[field.name]);
    setValues(defaults);
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4" onMouseDown={onClose}>
      <form
        role="dialog"
        aria-modal="true"
        aria-labelledby="settings-title"
        onSubmit={handleSubmit}
        onMouseDown={(event) => event.stopPropagation()}
        className="w-full max-w-lg rounded-lg border border-slate-200 bg-white shadow-xl"
      >
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3">
          <h2 id="settings-title" className="text-base font-semibold text-slate-900">Analysis settings</h2>
          <button type="button" onClick={onClose} className="rounded p-1 text-slate-500 hover:bg-slate-100" aria-label="Close settings">
            <X size={18} aria-hidden="true" />
          </button>
        </div>

        <div className="space-y-4 px-5 py-4">
          <p className="text-sm text-slate-600">
            These thresholds are project design decisions for the maintainability rules; the assignment does not define them.
            Changing them marks the current results as outdated until the code is analyzed again.
          </p>
          {SETTING_FIELDS.map((field) => (
            <div key={field.name}>
              <label htmlFor={field.name} className="flex items-baseline justify-between text-sm font-medium text-slate-800">
                {field.label}
                <span className="text-xs font-normal text-slate-500">default {DEFAULT_SETTINGS[field.name]}, range {field.min}-{field.max}</span>
              </label>
              <input
                id={field.name}
                type="number"
                min={field.min}
                max={field.max}
                step="1"
                value={values[field.name] ?? ''}
                onChange={(event) => setValues({ ...values, [field.name]: event.target.value })}
                aria-invalid={Boolean(errors[field.name])}
                aria-describedby={`${field.name}-help`}
                className={`mt-1 w-full rounded-md border px-3 py-1.5 text-sm focus:outline-none focus:ring-2 ${
                  errors[field.name] ? 'border-red-400 focus:ring-red-500/20' : 'border-slate-200 focus:border-blue-500 focus:ring-blue-500/20'
                }`}
              />
              <p id={`${field.name}-help`} className={`mt-1 text-xs ${errors[field.name] ? 'text-red-600' : 'text-slate-500'}`}>
                {errors[field.name] || field.help}
              </p>
            </div>
          ))}
        </div>

        <div className="flex items-center justify-between border-t border-slate-200 px-5 py-3">
          <button type="button" onClick={resetToDefaults} className="rounded-md px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100">
            Reset to Defaults
          </button>
          <div className="flex gap-2">
            <button type="button" onClick={onClose} className="rounded-md border border-slate-200 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50">
              Cancel
            </button>
            <button type="submit" disabled={hasErrors} className="rounded-md bg-blue-600 px-3 py-1.5 text-sm font-medium text-white hover:bg-blue-700 disabled:cursor-not-allowed disabled:bg-slate-300">
              Save Settings
            </button>
          </div>
        </div>
      </form>
    </div>
  );
}

export default SettingsDialog;

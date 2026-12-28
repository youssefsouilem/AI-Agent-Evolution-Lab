export default function ToggleSwitch({ checked, onChange, label, disabled = false }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      className={`m2-switch${checked ? ' on' : ''}`}
      onClick={() => onChange(!checked)}
    />
  );
}

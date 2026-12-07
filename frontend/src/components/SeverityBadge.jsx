import { SEVERITY_STYLES } from '../utils/issueUtils';

/** Severity label with icon and text, so it is readable without relying on color. */
function SeverityBadge({ severity }) {
  const style = SEVERITY_STYLES[severity] || SEVERITY_STYLES.Low;
  const Icon = style.icon;
  return (
    <span className={`inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-xs font-medium ring-1 ring-inset ${style.badge}`}>
      <Icon size={12} aria-hidden="true" />
      {severity}
    </span>
  );
}

export default SeverityBadge;

export default function EmptyState({ icon: Icon, title, text, action }) {
  return (
    <div className="ui-empty">
      {Icon && <div className="ui-empty-icon"><Icon size={26} /></div>}
      <h3>{title}</h3>
      {text && <p className="ui-muted">{text}</p>}
      {action}
    </div>
  );
}

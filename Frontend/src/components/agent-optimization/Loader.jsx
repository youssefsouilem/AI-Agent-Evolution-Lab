export default function Loader({ label = 'Chargement…' }) {
  return (
    <div className="ui-empty" role="status">
      <div className="ui-spinner" />
      <span className="ui-muted">{label}</span>
    </div>
  );
}

import { Link } from 'react-router-dom';

export default function PageHeader({ crumbs = [], title, subtitle, actions }) {
  return (
    <div className="ui-page-header">
      <div>
        {crumbs.length > 0 && (
          <nav className="ui-breadcrumb" aria-label="Fil d'Ariane">
            {crumbs.map((c, i) => (
              <span key={i}>{c.to ? <Link to={c.to}>{c.label}</Link> : c.label}{i < crumbs.length - 1 ? ' › ' : ''}</span>
            ))}
          </nav>
        )}
        <h1>{title}</h1>
        {subtitle && <p>{subtitle}</p>}
      </div>
      {actions && <div className="ui-page-actions">{actions}</div>}
    </div>
  );
}

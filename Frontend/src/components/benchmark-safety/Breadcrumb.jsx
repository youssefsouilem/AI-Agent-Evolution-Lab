import { useNavigate } from 'react-router-dom'

// Fil d'Ariane cliquable : items = [{ label, to? }] ; le dernier élément (sans « to ») est la page actuelle
export default function Breadcrumb({ items }) {
  const navigate = useNavigate()
  return (
    <nav className="crumb" aria-label="Fil d’Ariane">
      {items.map((it, i) => (
        <span key={i}>
          {i > 0 && <span className="sep" aria-hidden="true"> › </span>}
          {it.to
            ? <button className="lk" onClick={() => navigate(it.to)}>{it.label}</button>
            : <span aria-current="page">{it.label}</span>}
        </span>
      ))}
    </nav>
  )
}

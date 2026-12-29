import { useState } from 'react';

// server : serveur à modifier ; absent = ajout. Seul le transport HTTP est géré par M2.
export default function ServerFormModal({ server, onSubmit, onClose }) {
  const [form, setForm] = useState({ nom: server?.nom ?? '', adresse: server?.adresse ?? '', typeTransport: 'HTTP', secret: '' });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    try {
      await onSubmit(form);
    } catch (err) {
      setError(err.message);
      setSaving(false);
    }
  };

  return (
    <div className="m2-overlay" onClick={onClose}>
      <form className="m2-modal" onClick={(e) => e.stopPropagation()} onSubmit={handleSubmit}>
        <h2>{server ? 'Modifier le serveur MCP' : 'Ajouter un serveur MCP'}</h2>
        <label className="m2-field">
          Nom
          <input required value={form.nom} onChange={update('nom')} placeholder="Données ventes" />
        </label>
        <label className="m2-field">
          Adresse
          <input required value={form.adresse} onChange={update('adresse')} placeholder="http://localhost:8094" />
        </label>
        <label className="m2-field">
          Jeton d’accès (facultatif)
          <input type="password" autoComplete="off" value={form.secret} onChange={update('secret')} placeholder={server ? 'Laisser vide pour garder le jeton actuel' : 'Stocké chiffré, jamais réaffiché'} />
        </label>
        {error && <p className="m2-error" role="alert">{error}</p>}
        <div className="m2-actions">
          <button type="button" className="m2-btn-ghost" onClick={onClose}>Annuler</button>
          <button type="submit" className="m2-btn" disabled={saving}>
            {saving ? 'Enregistrement…' : server ? 'Enregistrer' : 'Ajouter le serveur'}
          </button>
        </div>
      </form>
    </div>
  );
}

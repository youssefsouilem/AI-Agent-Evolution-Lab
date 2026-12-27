import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.jsx'
import { startAuth } from './services/keycloak.js'

const root = createRoot(document.getElementById('root'))

// Connexion Keycloak d'abord, puis affichage du site.
startAuth()
  .then(() => root.render(
    <StrictMode>
      <App />
    </StrictMode>,
  ))
  .catch((error) => {
    console.error('Connexion Keycloak impossible', error)
    root.render(
      <div role="alert" style={{ maxWidth: 480, margin: '15vh auto', padding: 24, textAlign: 'center' }}>
        <h1 style={{ fontSize: 22 }}>Connexion impossible</h1>
        <p>Le service de connexion (Keycloak) ne répond pas. Vérifiez qu’il est démarré sur le port 8180.</p>
        <button type="button" onClick={() => window.location.assign('/')}>Réessayer</button>
      </div>,
    )
  })

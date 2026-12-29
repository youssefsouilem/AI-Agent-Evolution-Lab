import {
  Activity,
  BarChart2,
  Bot,
  ChevronDown,
  Compass,
  Grid2X2,
  HelpCircle,
  Home,
  Lock,
  LogOut,
  Radio,
  Menu,
  Sparkles,
  UserCheck,
  X,
} from 'lucide-react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { useAuth } from '../components/common/AuthContext'
import './main-layout.css'

export default function MainLayout() {
  const [mobileOpen, setMobileOpen] = useState(false)
  const [userMenuOpen, setUserMenuOpen] = useState(false)
  const location = useLocation()
  const { user, isAdmin, canAdmin, limits, usage, toggleRole, logout, toast, clearToast } = useAuth()

  // Expandable group states
  const isAgentRoute =
      location.pathname.startsWith('/agents') ||
      location.pathname.startsWith('/agent-models') ||
      location.pathname.startsWith('/agent-tests') ||
      location.pathname.startsWith('/agent-history') ||
      /^\/admin\/(agents|agent-executions|services|users|audit)(\/|$)/.test(location.pathname)

  const isMissionRoute = /^\/(missions|studio|executions|history)(\/|$)/.test(location.pathname) || /^\/admin(?:$|\/(missions|executions|settings|access)(?:\/|$))/.test(location.pathname)
  const isMonitoringRoute = location.pathname.startsWith('/monitoring')
  const isBenchmarkRoute = location.pathname.startsWith('/benchmark-safety')
  const isMcpRoute = location.pathname.startsWith('/mcp-security')
  const isOptimizationRoute = location.pathname.startsWith('/optimizations')

  const [agentsExpanded, setAgentsExpanded] = useState(true)
  const [missionsExpanded, setMissionsExpanded] = useState(false)
  const [monitoringExpanded, setMonitoringExpanded] = useState(false)
  const [benchmarkExpanded, setBenchmarkExpanded] = useState(false)
  const [mcpExpanded, setMcpExpanded] = useState(false)
  const [optimizationExpanded, setOptimizationExpanded] = useState(false)

  // Auto-expand active group
  useEffect(() => {
    if (isAgentRoute) setAgentsExpanded(true)
    if (isMissionRoute) setMissionsExpanded(true)
    if (isMonitoringRoute) setMonitoringExpanded(true)
    if (isBenchmarkRoute) setBenchmarkExpanded(true)
    if (isOptimizationRoute) setOptimizationExpanded(true)
    if (isMcpRoute) setMcpExpanded(true)
  }, [isAgentRoute, isMissionRoute, isMonitoringRoute, isBenchmarkRoute, isOptimizationRoute, isMcpRoute])

  const missionLinks = isAdmin
      ? [['/admin', 'Vue d’ensemble'], ['/admin/missions', 'Toutes les missions'], ['/admin/executions', 'Supervision des exécutions'], ['/admin/settings', 'Paramètres d’orchestration'], ['/admin/access', 'Autorisations']]
      : [['/missions/overview', 'Accueil'], ['/missions', 'Mes missions'], ['/studio', 'Mission Studio'], ['/executions', 'Exécutions'], ['/history', 'Historique']]

  const benchmarkLinks = isAdmin
      ? [['/benchmark-safety/administration', 'Administration'], ['/benchmark-safety/securite', 'Sécurité']]
      : [
        ['/benchmark-safety/accueil', 'Studio'],
        ['/benchmark-safety/mes-benchmarks', 'Mes benchmarks'],
        ['/benchmark-safety/securite', 'Sécurité'],
        ['/benchmark-safety/nouveau', 'Nouveau benchmark'],
      ]

  const mcpLinks = isAdmin
      ? [['/mcp-security/admin/connectors', 'Connecteurs'], ['/mcp-security/admin/servers', 'Serveurs MCP'], ['/mcp-security/admin/tools', 'Permissions des outils'], ['/mcp-security/tools', 'Outils disponibles']]
      : [['/mcp-security/tools', 'Outils disponibles'], ['/mcp-security/my-agents', 'Outils de mes agents']]

  const optimizationLinks = isAdmin
      ? [['/optimizations/admin', 'Vue d’ensemble'], ['/optimizations/admin/studies', 'Toutes les études'], ['/optimizations/admin/services', 'Services']]
      : [['/optimizations', 'Accueil'], ['/optimizations/list', 'Mes optimisations'], ['/optimizations/new', 'Nouvelle optimisation'], ['/optimizations/active', 'Suivi en direct']]

  const isMock = import.meta.env.VITE_USE_MOCK === 'true'
  const agentLinks = isAdmin
      ? [['/admin/services', 'Réglages et diagnostic IA'], ['/admin/agents', 'Supervision des agents'], ['/admin/agent-executions', 'Exécutions et erreurs'], ['/admin/users', 'Utilisateurs et quotas'], ['/admin/audit', 'Journal d’audit']]
      : [['/agents', 'Mes agents'], ['/agents/new', 'Nouvel agent'], ['/agent-models', 'Modèles LLM'], ['/agent-tests', 'Tests'], ['/agent-history', 'Historique']]

  return (
      <div className="m6-root">
        {/* Mobile hamburger button */}
        <button
            type="button"
            className="m6-mobile-menu"
            onClick={() => setMobileOpen(true)}
            aria-label="Ouvrir le menu"
        >
          <Menu size={20} />
        </button>

        {/* Main Sidebar */}
        <aside className={`m6-sidebar ${mobileOpen ? 'm6-sidebar-open' : ''}`}>
          {/* Brand Logo Header */}
          <div className="m6-brand">
            <div className="m6-brand-icon">
              <Grid2X2 size={21} />
            </div>
            <div>
              <strong>Evolution Lab</strong>
              <small>AI AGENT EVOLUTION LAB</small>
            </div>
          </div>

          {/* Workspace pill */}
          <div className="m6-workspace">
            <span className="m6-workspace-icon">E</span>
            <strong>AI Agent Evolution Lab</strong>
            <ChevronDown size={15} />
          </div>

          {/* Scrollable Navigation container */}
          <div className="m6-nav-scroll">
            <div className="m6-side-label">PLATEFORME</div>

            <nav className="m6-nav">
              {/* 1. Accueil */}
              <NavLink
                  to="/"
                  end
                  onClick={() => setMobileOpen(false)}
                  className={({ isActive }) => (isActive ? 'active' : '')}
              >
                <Home size={18} />
                <span>Accueil</span>
              </NavLink>

              {/* 2. Agents (M1) - Expandable */}
              <div className="m6-nav-group">
                <button
                    type="button"
                    className={`m6-group-header ${isAgentRoute ? 'group-active' : ''}`}
                    onClick={() => setAgentsExpanded(!agentsExpanded)}
                    aria-expanded={agentsExpanded}
                >
                  <Bot size={18} />
                  <span>{isAdmin ? 'Administration des agents' : 'Agents'}</span>
                  <ChevronDown
                      size={14}
                      className={`m6-chevron ${agentsExpanded ? 'expanded' : ''}`}
                  />
                </button>

                {agentsExpanded && (
                    <div className="m6-sub-nav">
                      {agentLinks.map(([path, label]) => (
                          <NavLink key={path} to={path} end onClick={() => setMobileOpen(false)}
                                   className={({ isActive }) => isActive ? 'active' : ''}>
                            <span>{label}</span>
                          </NavLink>
                      ))}

                      {!isAdmin && limits?.maxAgents && (
                          <div className="m6-quota-widget" title={`Quota: ${usage?.agents ?? 0} sur ${limits.maxAgents} agents utilisés`}>
                            <div className="m6-quota-header">
                              <span>Quota agents</span>
                              <strong>{usage?.agents ?? 0}/{limits.maxAgents}</strong>
                            </div>
                            <div className="m6-quota-bar">
                              <div
                                  className={`m6-quota-fill ${(usage?.agents ?? 0) >= limits.maxAgents ? 'exceeded' : ''}`}
                                  style={{
                                    width: `${Math.min(100, Math.round(((usage?.agents ?? 0) / limits.maxAgents) * 100))}%`,
                                  }}
                              />
                            </div>
                          </div>
                      )}
                    </div>
                )}
              </div>

              {/* 3. Sécurité MCP (M2) - Expandable */}
              <div className="m6-nav-group">
                <button
                    type="button"
                    className={`m6-group-header ${isMcpRoute ? 'group-active' : ''}`}
                    onClick={() => setMcpExpanded(!mcpExpanded)}
                    aria-expanded={mcpExpanded}
                >
                  <Lock size={18} />
                  <span>Sécurité MCP</span>
                  <ChevronDown
                      size={14}
                      className={`m6-chevron ${mcpExpanded ? 'expanded' : ''}`}
                  />
                </button>

                {mcpExpanded && (
                    <div className="m6-sub-nav">
                      {mcpLinks.map(([path, label]) => (
                          <NavLink key={path} to={path} end onClick={() => setMobileOpen(false)}
                                   className={({ isActive }) => isActive ? 'active' : ''}>
                            <span>{label}</span>
                          </NavLink>
                      ))}
                    </div>
                )}
              </div>

              {/* 4. Missions (M3) - Expandable */}
              <div className="m6-nav-group">
                <button
                    type="button"
                    className={`m6-group-header ${isMissionRoute ? 'group-active' : ''}`}
                    onClick={() => setMissionsExpanded(!missionsExpanded)}
                    aria-expanded={missionsExpanded}
                >
                  <Compass size={18} />
                  <span>Missions</span>
                  <ChevronDown
                      size={14}
                      className={`m6-chevron ${missionsExpanded ? 'expanded' : ''}`}
                  />
                </button>

                {missionsExpanded && (
                    <div className="m6-sub-nav">
                      {missionLinks.map(([path, label]) => (
                          <NavLink key={path} to={path} end onClick={() => setMobileOpen(false)}
                                   className={({ isActive }) => isActive ? 'active' : ''}>
                            <span>{label}</span>
                          </NavLink>
                      ))}
                    </div>
                )}
              </div>

              {/* 5. Benchmark & Safety (M4) - Expandable */}
              <div className="m6-nav-group">
                <button
                    type="button"
                    className={`m6-group-header ${isBenchmarkRoute ? 'group-active' : ''}`}
                    onClick={() => setBenchmarkExpanded(!benchmarkExpanded)}
                    aria-expanded={benchmarkExpanded}
                >
                  <BarChart2 size={18} />
                  <span>Benchmark & Safety</span>
                  <ChevronDown
                      size={14}
                      className={`m6-chevron ${benchmarkExpanded ? 'expanded' : ''}`}
                  />
                </button>

                {benchmarkExpanded && (
                    <div className="m6-sub-nav">
                      {benchmarkLinks.map(([path, label]) => (
                          <NavLink key={path} to={path} end onClick={() => setMobileOpen(false)}
                                   className={({ isActive }) => isActive ? 'active' : ''}>
                            <span>{label}</span>
                          </NavLink>
                      ))}
                    </div>
                )}
              </div>

              {/* 6. Optimisation (M5) - Expandable */}
              <div className="m6-nav-group">
                <button
                    type="button"
                    className={`m6-group-header ${isOptimizationRoute ? 'group-active' : ''}`}
                    onClick={() => setOptimizationExpanded(!optimizationExpanded)}
                    aria-expanded={optimizationExpanded}
                >
                  <Sparkles size={18} />
                  <span>Optimisation</span>
                  <ChevronDown
                      size={14}
                      className={`m6-chevron ${optimizationExpanded ? 'expanded' : ''}`}
                  />
                </button>

                {optimizationExpanded && (
                    <div className="m6-sub-nav">
                      {optimizationLinks.map(([path, label]) => (
                          <NavLink key={path} to={path} end onClick={() => setMobileOpen(false)}
                                   className={({ isActive }) => isActive ? 'active' : ''}>
                            <span>{label}</span>
                          </NavLink>
                      ))}
                    </div>
                )}
              </div>

              {/* 7. Monitoring (M6) - Expandable / Working */}
              <div className="m6-nav-group">
                <button
                    type="button"
                    className={`m6-group-header ${isMonitoringRoute ? 'group-active' : ''}`}
                    onClick={() => setMonitoringExpanded(!monitoringExpanded)}
                    aria-expanded={monitoringExpanded}
                >
                  <Activity size={18} />
                  <span>Monitoring</span>
                  <ChevronDown
                      size={14}
                      className={`m6-chevron ${monitoringExpanded ? 'expanded' : ''}`}
                  />
                </button>

                {monitoringExpanded && (
                    <div className="m6-sub-nav">
                      <NavLink
                          to="/monitoring"
                          end
                          onClick={() => setMobileOpen(false)}
                          className={({ isActive }) => (isActive ? 'active' : '')}
                      >
                        <span>Tableau de bord</span>
                      </NavLink>
                      <NavLink
                          to="/monitoring/checks"
                          onClick={() => setMobileOpen(false)}
                          className={({ isActive }) => (isActive ? 'active' : '')}
                      >
                        <span>Vérifications</span>
                      </NavLink>
                      <NavLink
                          to="/monitoring/engine"
                          onClick={() => setMobileOpen(false)}
                          className={({ isActive }) => (isActive ? 'active' : '')}
                      >
                        <span>Console du moteur</span>
                      </NavLink>
                      <NavLink
                          to="/monitoring/alerts"
                          onClick={() => setMobileOpen(false)}
                          className={({ isActive }) => (isActive ? 'active' : '')}
                      >
                        <span>Alertes</span>
                      </NavLink>
                      <NavLink
                          to="/monitoring/models"
                          onClick={() => setMobileOpen(false)}
                          className={({ isActive }) => (isActive ? 'active' : '')}
                      >
                        <span>Modèles</span>
                      </NavLink>
                      <NavLink
                          to="/monitoring/engine"
                          onClick={() => setMobileOpen(false)}
                          className={({ isActive }) => (isActive ? 'active' : '')}
                      >
                        <Radio size={14} />
                        <span>Tester le moteur IA</span>
                      </NavLink>
                    </div>
                )}
              </div>
              <div className="m6-nav-group">
                <NavLink to={isAdmin ? '/admin/analytics' : '/analytics'} end className={({isActive}) => isActive ? 'active' : ''}><BarChart2 size={18} /><span>Journalisation & analyse M7</span></NavLink>
                <div className="m6-sub-nav">
                  {(isAdmin ? [['', 'Vue d’ensemble'], ['/sources', 'Sources & collecte'], ['/history', 'Audit des événements'], ['/relations', 'Graphe de connaissances'], ['/assistant', 'Assistant KAG'], ['/reports', 'Rapports']] : [['', 'Vue d’ensemble'], ['/history', 'Mon historique'], ['/relations', 'Explorateur de relations'], ['/assistant', 'Assistant KAG'], ['/reports', 'Mes rapports']]).map(([path, label]) => <NavLink key={path} to={`${isAdmin ? '/admin/analytics' : '/analytics'}${path}`} end onClick={() => setMobileOpen(false)} className={({isActive}) => isActive ? 'active' : ''}>{label}</NavLink>)}
                </div>
              </div>
            </nav>

          </div>

          {/* Sidebar Footer */}
          <div className="m6-sidebar-footer">
            {isMock && (
                <div className="m6-demo">
                  <HelpCircle size={15} />
                  <span>Mode démonstration</span>
                </div>
            )}

            <div className="m6-divider" />

            {/* User Block with interactive Role Switcher dropdown */}
            <div className="m6-user-container">
              <button
                  type="button"
                  className="m6-user-button"
                  onClick={() => setUserMenuOpen(!userMenuOpen)}
                  aria-label="Menu utilisateur"
                  aria-expanded={userMenuOpen}
              >
                <div className="m6-user-avatar">
                  {isAdmin ? 'A' : 'U'}
                </div>
                <div className="m6-user-details">
                  <strong>{user.name}</strong>
                  <small>{isAdmin ? 'Administrateur' : 'Utilisateur'}</small>
                </div>
                <ChevronDown
                    size={14}
                    className={`m6-chevron ${userMenuOpen ? 'expanded' : ''}`}
                    style={{ marginLeft: 'auto' }}
                />
              </button>

              {userMenuOpen && (
                  <div className="m6-user-menu" onMouseLeave={() => setUserMenuOpen(false)}>
                    <div className="m6-user-menu-header">
                      <strong>{user.name}</strong>
                      <span className="m6-user-role-badge">
                    {isAdmin ? 'Administrateur' : 'Utilisateur'}
                  </span>
                    </div>

                    <div className="m6-user-menu-divider" />

                    {isMock && (
                        <button
                            type="button"
                            className="m6-user-menu-item"
                            onClick={() => {
                              toggleRole()
                              setUserMenuOpen(false)
                            }}
                        >
                          <UserCheck size={14} />
                          <span>
                      Changer de rôle (démo) → {isAdmin ? 'Utilisateur' : 'Administrateur'}
                    </span>
                        </button>
                    )}

                    <button
                        type="button"
                        className="m6-user-menu-item"
                        onClick={() => {
                          logout()
                          setUserMenuOpen(false)
                        }}
                    >
                      <LogOut size={14} />
                      <span>Se déconnecter</span>
                    </button>
                  </div>
              )}
            </div>
          </div>

          {/* Mobile close button */}
          {mobileOpen && (
              <button
                  type="button"
                  className="m6-close-menu"
                  onClick={() => setMobileOpen(false)}
                  aria-label="Fermer le menu"
              >
                <X size={20} />
              </button>
          )}
        </aside>

        {/* Main page content */}
        <main className={`m6-main ${isMissionRoute ? 'm6-main-missions' : ''}`}>
          {toast && (
              <div className="m6-toast" role="status">
                <span>{toast}</span>
                <button type="button" onClick={clearToast} aria-label="Fermer notification">
                  <X size={14} />
                </button>
              </div>
          )}
          <Outlet />
        </main>
      </div>
  )
}
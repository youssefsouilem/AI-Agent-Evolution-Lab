# React + Vite

This template provides a minimal setup to get React working in Vite with HMR and some Oxlint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the Oxlint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and Oxlint's TypeScript related rules in your project.

## M3 Missions integration

Missions is enabled in the shared home page and sidebar. User routes are `/missions/overview`, `/missions`, `/studio`, `/executions` and `/history`. The existing platform role selector switches the M3 menu to `/admin`, `/admin/missions`, `/admin/executions`, `/admin/settings` and `/admin/access`. These are demo UI roles; server authorization remains the backend’s responsibility.

M3 requests use `/m3-api` in development, proxied to `http://localhost:8083`. This keeps them separate from the existing M1 and M6 `/api` proxies. For a production deployment, configure `VITE_M3_API_URL` at build time and allow that frontend origin in the M3 backend. The default production URL is `http://localhost:8083`.

`MissionModule` mounts the M3 providers and scoped styles. `missionAgentApi.js` and `missionMonitoringApi.js` are M3-specific clients; the existing M1 `agentApi.js` and M6 `monitoringApi.js` remain separate. Administrator orchestration settings use the M3 backend API.

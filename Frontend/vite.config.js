import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/m7-api': {target: 'http://localhost:8089', changeOrigin: true, rewrite: path => path.replace(/^\/m7-api/, '/m7')},
      '/m3-api': {
        target: 'http://localhost:8083',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/m3-api/, ''),
      },
      '/api/agents': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/api/executions': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/api/me': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/api/llm': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/api/admin': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/m1-health': {
        target: 'http://localhost:8081',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/m1-health/, '/actuator/health'),
      },
      // M4 (Benchmark & Safety) : routes envoyées vers M4 (8084) ; doivent rester AVANT '/api'
      ...Object.fromEntries(
        ['/api/benchmarks', '/api/safety-tests', '/api/safety-results', '/api/requests', '/api/evaluations', '/api/dev'].map(
          (route) => [route, { target: 'http://localhost:8084', changeOrigin: true }],
        ),
      ),
      // M2 (MCP & Security) : par la Gateway (8089) ; doit rester AVANT '/api'
      ...Object.fromEntries(
        ['/api/tools', '/api/tool-connections', '/api/connectors', '/api/policies'].map(
          (route) => [route, { target: 'http://localhost:8089', changeOrigin: true }],
        ),
      ),
      // M5 (Optimisation) : par la Gateway (8089) ; doit rester AVANT '/api'
      '/api/optimizations': {
        target: 'http://localhost:8089',
        changeOrigin: true,
      },
      '/api': {
        target: 'http://localhost:8086',
        changeOrigin: true,
      },
    },
  },
})

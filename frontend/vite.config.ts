import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    strictPort: true,
    // The browser only talks to Vite, which passes /api on to Spring Boot. So the backend needs no CORS setup.
    proxy: { '/api': process.env.API_URL ?? 'http://localhost:8091' },
  },
})

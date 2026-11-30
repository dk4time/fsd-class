import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// In development the browser talks only to Vite (http://localhost:5173).
// Vite forwards every /api call to Spring Boot, so for the browser it is the SAME origin:
// the HttpOnly cookie is sent automatically and no CORS is involved.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
});

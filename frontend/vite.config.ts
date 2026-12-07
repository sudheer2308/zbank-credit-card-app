/// <reference types="vitest" />
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// The browser only talks to the Vite dev server (same origin). Vite forwards /api calls to the
// right microservice, so no CORS configuration is needed on the backend for local development.
const apiGateway = process.env.API_GATEWAY_URL ?? 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': apiGateway,
    },
  },
  test: {
    environment: 'jsdom',
    environmentOptions: { jsdom: { url: 'http://localhost' } },
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
  },
});

import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    // During development, API calls are forwarded to the Express backend
    proxy: {
      '/api': 'http://localhost:5000',
    },
    // The built-in examples are read from the shared ../examples folder
    fs: {
      allow: ['..'],
    },
  },
  build: {
    chunkSizeWarningLimit: 4000,
  },
});

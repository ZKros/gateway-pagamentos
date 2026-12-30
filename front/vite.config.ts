import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    host: '127.0.0.1',
    // Mesma origem para front e API, como no Nginx do compose: não precisa de CORS.
    proxy: { '/v1': 'http://127.0.0.1:8310' },
  },
});

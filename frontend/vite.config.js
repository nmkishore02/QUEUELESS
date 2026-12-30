import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Port 5174: Vite's default 5173 is used by another application on this
// machine. strictPort makes Vite fail loudly instead of silently picking
// another port, because the backend's CORS list names this exact origin.
export default defineConfig({
  plugins: [react()],
  server: { port: 5174, strictPort: true },
  preview: { port: 5174, strictPort: true },
});

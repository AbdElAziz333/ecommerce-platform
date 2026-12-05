import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // image URLs are relative (/media/products/1/abc.jpg), so the dev server must forward them like /api
  server: { proxy: { "/media": "http://localhost:8081" } }
})

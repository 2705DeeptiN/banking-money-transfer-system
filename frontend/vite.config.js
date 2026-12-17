import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { URL } from 'node:url'
import process from 'node:process'

// This policy intersects with Vercel's response headers. Generate it from the
// same public setting as the client so each build permits only its own API.
function apiPolicy() {
  let source = "'self'"
  return {
    name: 'api-origin-policy',
    apply: 'build',
    configResolved({ env }) {
      const value = env.VITE_API_BASE_URL
      if (!value && !process.env.VERCEL) return
      if (!value) throw new Error('Set VITE_API_BASE_URL on Vercel')
      const url = new URL(value)
      const local = !process.env.VERCEL && ['localhost', '127.0.0.1'].includes(url.hostname)
      if (
        (url.protocol !== 'https:' && !(local && url.protocol === 'http:')) ||
        url.username || url.password || url.search || url.hash ||
        !/^\/api\/v1\/?$/.test(url.pathname)
      ) {
        throw new Error('Expected an HTTPS API URL ending in /api/v1')
      }
      source = url.origin
    },
    transformIndexHtml() {
      return [{
        tag: 'meta',
        attrs: { 'http-equiv': 'Content-Security-Policy', content: 'connect-src ' + source },
        injectTo: 'head-prepend',
      }]
    },
  }
}

export default defineConfig({
  plugins: [react(), tailwindcss(), apiPolicy()],
  envDir: '..',
  server: { host: 'localhost', port: 5173, strictPort: true },
})

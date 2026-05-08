import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const isDesktopMode = mode === 'desktop'

  return {
    base: isDesktopMode ? './' : '/',
    plugins: [react()],
    build: isDesktopMode
      ? {
          outDir: '../desktop-workbench/renderer-dist',
          emptyOutDir: true,
        }
      : undefined,
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      allowedHosts: true,
      proxy: {
        '/api': {
          target: 'http://127.0.0.1:18081',
          changeOrigin: true,
        },
      },
    },
  }
})

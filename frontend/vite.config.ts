import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // 화면에서 부르는 /api 요청은 Spring으로 넘긴다.
    proxy: { '/api': 'http://127.0.0.1:8080' },
  },
  test: { environment: 'jsdom' },
})

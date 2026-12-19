import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  server: {
    port: 5174,
    proxy: {
      '/api': { target: 'http://127.0.0.1:8081', changeOrigin: true },
      '/admin': { target: 'http://127.0.0.1:8081', changeOrigin: true },
      '/files': { target: 'http://127.0.0.1:8081', changeOrigin: true },
    },
  },
  build: {
    // 已按 vue / element-plus / echarts 拆分 vendor，第三方库单包仍超过 500kB，按实际体积设置阈值
    chunkSizeWarningLimit: 1200,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('node_modules')) return undefined
          if (id.includes('element-plus') || id.includes('@element-plus')) return 'vendor-element'
          if (id.includes('echarts') || id.includes('zrender')) return 'vendor-chart'
          if (id.includes('/vue/') || id.includes('vue-router') || id.includes('pinia') || id.includes('@vue')) return 'vendor-vue'
          return 'vendor-common'
        },
      },
    },
  },
})

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueJsx from '@vitejs/plugin-vue-jsx'
import { resolve } from 'path'

const devProxyTarget = process.env.VITE_DEV_PROXY_TARGET || 'http://127.0.0.1:8989'

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [vue(), vueJsx()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src')
    }
  },
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: devProxyTarget,
        changeOrigin: true
      },
      '/uploads': {
        target: devProxyTarget,
        changeOrigin: true
      }
    }
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('node_modules')) return undefined
          if (/node_modules\/(vue|vue-router|pinia|@vue)\//.test(id)) return 'vue-vendor'
          if (/node_modules\/(element-plus|@element-plus)\//.test(id)) return 'element-plus'
          if (/node_modules\/(echarts|zrender)\//.test(id)) return 'echarts'
          if (/node_modules\/@fullcalendar\//.test(id)) return 'fullcalendar'
          return undefined
        }
      }
    }
  },
  test: {
    environment: 'happy-dom',
    globals: true
  }
})

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
    plugins: [vue()],
    server: {
        port: 5173,
        proxy: {
            // 代理后端的 API 接口请求
            '/api': {
                target: 'http://localhost:8080',
                changeOrigin: true
            },
            // 💡 新增：把海报图片的请求也乖乖交给 Java 后端处理！
            '/posters': {
                target: 'http://localhost:8080',
                changeOrigin: true
            }
        }
    }
})
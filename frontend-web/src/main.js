import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import './styles/web.css'

const app = createApp(App)
app.config.errorHandler = (err, _instance, info) => {
  console.error('[WebVueError]', info, err)
}
app.use(createPinia()).use(router).mount('#app')

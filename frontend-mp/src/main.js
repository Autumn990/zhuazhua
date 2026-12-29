import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './styles/mp.css'

const app = createApp(App)
app.config.errorHandler = (err) => {
  console.error('[mp error]', err)
}
app.use(router).mount('#app')

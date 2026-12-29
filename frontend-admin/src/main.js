import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import {
  ArrowRight, BellFilled, ChatDotRound, Checked, DocumentChecked, Expand, Fold,
  Goods, Guide, HomeFilled, House, Lightning, LocationFilled, Plus, Reading,
  Search, Setting, ShoppingBag, Stamp, SwitchButton, Tickets, TrendCharts, User, Van,
} from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import './styles/admin.css'

const usedIcons = {
  ArrowRight, BellFilled, ChatDotRound, Checked, DocumentChecked, Expand, Fold,
  Goods, Guide, HomeFilled, House, Lightning, LocationFilled, Plus, Reading,
  Search, Setting, ShoppingBag, Stamp, SwitchButton, Tickets, TrendCharts, User, Van,
}

const app = createApp(App)
for (const [key, comp] of Object.entries(usedIcons)) {
  app.component(key, comp)
}
app.config.errorHandler = (err, _instance, info) => {
  console.error('[AdminVueError]', info, err)
}
app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')

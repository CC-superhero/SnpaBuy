import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import 'element-plus/theme-chalk/base.css'
import './assets/styles.css'
import './assets/controls.css'
import './assets/effects.css'

createApp(App).use(router).mount('#app')

import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './assets/main.css'

// 1. Importações do FontAwesome
import { library } from '@fortawesome/fontawesome-svg-core'
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome'

// 2. Importação de todos os ícones que usamos (Solid)
import {
  faPlus,
  faRepeat,
  faPenToSquare,
  faTrashCan,
  faXmark,
  faCheck,
  faChevronDown,
  faTriangleExclamation,
  faCircleCheck,
  faCircleExclamation,
  faSpinner,
  faArrowLeft,
  faArrowRight,
  faChevronLeft,
  faChevronRight,
  faFilePdf,
  faChartLine,
  faChartPie,
  faExchangeAlt,
  faTags,
  faFileAlt,
  faSignOutAlt,
  faCalendarAlt,
  faEye,
  faEyeSlash,
  faMoon,
  faSun,
  faArrowUp,
  faArrowDown,
  faDownload,
  faArrowRightLong,
  faMagnifyingGlass,
  faSliders,
  faCoins
} from '@fortawesome/free-solid-svg-icons'

// 3. Adicionando à biblioteca global
library.add(
  faPlus,
  faRepeat,
  faPenToSquare,
  faTrashCan,
  faXmark,
  faCheck,
  faChevronDown,
  faTriangleExclamation,
  faCircleCheck,
  faCircleExclamation,
  faSpinner,
  faArrowLeft,
  faArrowRight,
  faChevronLeft,
  faChevronRight,
  faFilePdf,
  faChartLine,
  faChartPie,
  faExchangeAlt,
  faTags,
  faFileAlt,
  faSignOutAlt,
  faCalendarAlt,
  faEye,
  faEyeSlash,
  faMoon,
  faSun,
  faArrowUp,
  faArrowDown,
  faDownload,
  faArrowRightLong,
  faMagnifyingGlass,
  faSliders,
  faCoins
)

const app = createApp(App)

// 4. Registrar o componente globalmente ANTES do router/mount
app.component('font-awesome-icon', FontAwesomeIcon)

app.use(router)
app.mount('#app')

if ('serviceWorker' in navigator && import.meta.env.PROD) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch((err) => {
      console.error('Falha ao registrar service worker:', err)
    })
  })
}

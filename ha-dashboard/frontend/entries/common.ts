import 'vite/modulepreload-polyfill'
import '../styles/common.css'
import Alpine from '@alpinejs/csp'
import '../components/dialogs'
import '../components/reference'
import { guardSubmissions, initPasswords } from '../components/forms'
import { ArrowUp, Bell, FileSpreadsheet, FileText, House, UserRound, createIcons } from 'lucide'
import { initInputs } from '../components/inputs'
import { initMailSuggestion } from '../components/mail'
import { initPageTop } from '../components/navigation'

Alpine.data('newsItem', () => ({
  expanded: false,
  toggle() {
    this.expanded = !this.expanded
  },
}))

createIcons({ icons: { ArrowUp, Bell, FileSpreadsheet, FileText, House, UserRound }, attrs: { width: 20, height: 20 } })
const canvas = document.querySelector<HTMLCanvasElement>('canvas[data-chart]')
if (canvas) {
  void import('../components/health-chart').then(({ drawHealthChart }) => drawHealthChart(canvas))
}

initInputs()
guardSubmissions()
initPasswords()
initMailSuggestion()
initPageTop()
for (const button of document.querySelectorAll('[data-history-back]')) {
  button.addEventListener('click', () => history.back())
}
Alpine.start()

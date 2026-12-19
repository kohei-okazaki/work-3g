import 'vite/modulepreload-polyfill'
import '../styles/common.css'
import Alpine from '@alpinejs/csp'
import '../components/dialogs'
import '../components/reference'
import { guardSubmissions, initPasswords } from '../components/forms'
import { initInputPlugins } from '../components/input-plugins'
import { initMailSuggestion } from '../components/mail'
import { initPageTop } from '../components/navigation'

Alpine.data('newsItem', () => ({
  expanded: false,
  toggle() {
    this.expanded = !this.expanded
  },
}))

initInputPlugins()
guardSubmissions()
initPasswords()
initMailSuggestion()
initPageTop()
for (const button of document.querySelectorAll('[data-history-back]')) {
  button.addEventListener('click', () => history.back())
}
Alpine.start()

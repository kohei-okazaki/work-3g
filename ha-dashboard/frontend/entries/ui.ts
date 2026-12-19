import 'vite/modulepreload-polyfill'
import '../styles/ui.css'
import Alpine from '@alpinejs/csp'
import {
  Activity, ArrowUp, Bell, BookOpen, CalendarCheck, ChartNoAxesCombined, ChevronDown,
  ChevronRight, CircleAlert, CircleCheck, CircleQuestionMark, ClipboardList, Eye, EyeOff,
  FileSpreadsheet, FileText, Flame, HeartPulse, House, LogOut, Mail, Menu, Plus, Scale,
  Settings, Target, Upload, Wind, X, createIcons,
} from 'lucide'
import '../components/dialogs'
import '../components/reference'
import { guardSubmissions, initPasswords } from '../components/forms'
import { initInputs } from '../components/inputs'
import { initMailSuggestion } from '../components/mail'
import { initPageTop } from '../components/navigation'

Alpine.data('newsItem', () => ({
  expanded: false,
  toggle() {
    this.expanded = !this.expanded
  },
}))

createIcons({
  icons: {
    Activity, ArrowUp, Bell, BookOpen, CalendarCheck, ChartNoAxesCombined, ChevronDown,
    ChevronRight, CircleAlert, CircleCheck, CircleQuestionMark, ClipboardList, Eye, EyeOff,
    FileSpreadsheet, FileText, Flame, HeartPulse, House, LogOut, Mail, Menu, Plus, Scale,
    Settings, Target, Upload, Wind, X,
  },
  attrs: { width: 20, height: 20, 'aria-hidden': 'true' },
})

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

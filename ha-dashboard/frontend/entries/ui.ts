import 'vite/modulepreload-polyfill'
import '../styles/ui.css'
import Alpine from '@alpinejs/csp'
import {
  Activity, ArrowDownRight, ArrowUp, ArrowUpRight, Bell, BookOpen, Calendar, ChartNoAxesCombined, ChevronDown,
  ChevronRight, CircleAlert, CircleCheck, CircleQuestionMark, ClipboardList, Clock, Equal, Eye, EyeOff,
  FileSpreadsheet, FileText, Flame, HeartPulse, House, Info, LogOut, Mail, Menu, Moon, Pencil, Plus, Scale,
  Settings, Sun, Table2, Target, Upload, Wind, X, createIcons,
} from 'lucide'
import { drawIndicators } from '../components/indicators'
import { initDates } from '../components/dates'
import '../components/dialogs'
import '../components/reference'
import { guardSubmissions, initPasswords } from '../components/forms'
import { initInputs } from '../components/inputs'
import { initWorkout } from '../components/workout'
import { initPageTop } from '../components/navigation'
import { initTheme } from '../components/theme'

initTheme()
initDates()

Alpine.data('newsItem', () => ({
  expanded: false,
  toggle() {
    this.expanded = !this.expanded
  },
}))

createIcons({
  icons: {
    Activity, ArrowDownRight, ArrowUp, ArrowUpRight, Bell, BookOpen, Calendar, ChartNoAxesCombined, ChevronDown,
    ChevronRight, CircleAlert, CircleCheck, CircleQuestionMark, ClipboardList, Clock, Equal, Eye, EyeOff,
    FileSpreadsheet, FileText, Flame, HeartPulse, House, Info, LogOut, Mail, Menu, Moon, Pencil, Plus, Scale,
    Settings, Sun, Table2, Target, Upload, Wind, X,
  },
  attrs: { width: 20, height: 20, 'aria-hidden': 'true' },
})

const canvases = document.querySelectorAll<HTMLCanvasElement>('canvas[data-chart]')
if (canvases.length) {
  const observer = new IntersectionObserver(entries => {
    for (const { target, isIntersecting } of entries) {
      if (!isIntersecting || !(target instanceof HTMLCanvasElement)) continue
      observer.unobserve(target)
      void loadChart(target)
    }
  }, { rootMargin: '120px' })
  for (const canvas of canvases) {
    if (canvas.dataset.chart === 'top') drawIndicators()
    observer.observe(canvas)
  }
}

async function loadChart(canvas: HTMLCanvasElement) {
  const status = document.getElementById(canvas.id + '-loading')
  try {
    const { drawHealthChart } = await import('../components/health-chart')
    if (!canvas.isConnected) return
    drawHealthChart(canvas)
    if (status) status.hidden = true
  } catch {
    if (!canvas.isConnected) return
    canvas.parentElement!.hidden = true
    if (status) status.textContent = 'グラフを表示できません。下の表で数値を確認できます。'
  }
}

initInputs()
guardSubmissions()
const workoutForm = document.querySelector<HTMLFormElement>('#workout-form')
if (workoutForm) initWorkout(workoutForm)
initPasswords()
if (document.getElementById('suggest')) {
  void import('../components/mail').then(({ initMailSuggestion }) => initMailSuggestion())
}
initPageTop()
for (const button of document.querySelectorAll('[data-history-back]')) {
  button.addEventListener('click', () => history.back())
}
Alpine.start()

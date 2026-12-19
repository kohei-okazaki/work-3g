import 'vite/modulepreload-polyfill'
import '../styles/ui.css'
import Alpine from '@alpinejs/csp'
import '../components/dialogs'
import { guardSubmissions, initPasswords } from '../components/forms'
import { CircleQuestionMark, Eye, EyeOff, createIcons } from 'lucide'
import { initInputs } from '../components/inputs'

createIcons({ icons: { CircleQuestionMark, Eye, EyeOff }, attrs: { width: 20, height: 20 } })
initInputs()
initPasswords()
guardSubmissions()
Alpine.start()

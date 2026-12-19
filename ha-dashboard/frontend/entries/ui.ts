import 'vite/modulepreload-polyfill'
import '../styles/ui.css'
import Alpine from '@alpinejs/csp'
import '../components/dialogs'
import { guardSubmissions, initPasswords } from '../components/forms'

initPasswords()
guardSubmissions()
Alpine.start()

for (const form of document.querySelectorAll<HTMLFormElement>('form[data-ui-form]')) {
  const fields = form.querySelectorAll<HTMLInputElement>('input[data-field]')
  const progress = form.querySelector('progress')

  function updateProgress() {
    if (progress) progress.value = Array.from(fields).filter(field => field.value).length
  }

  for (const field of fields) {
    const error = document.getElementById(field.id + '-error')
    if (!error) continue
    const validate = () => {
      const invalid = !field.validity.valid
      field.setAttribute('aria-invalid', String(invalid))
      error.hidden = !invalid
      if (invalid) {
        error.textContent = field.validity.valueMissing
          ? '入力してください。'
          : field.dataset.formatError ?? field.validationMessage
      }
    }
    field.addEventListener('invalid', validate)
    field.addEventListener('input', () => {
      if (!error.hidden) validate()
    })
  }

  form.addEventListener('input', updateProgress)
  form.addEventListener('reset', () => window.setTimeout(updateProgress))
  window.addEventListener('pageshow', updateProgress)
}

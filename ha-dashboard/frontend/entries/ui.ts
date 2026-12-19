import 'vite/modulepreload-polyfill'
import '../styles/ui.css'

for (const button of document.querySelectorAll<HTMLButtonElement>('button[data-dialog]')) {
  const dialog = document.getElementById(button.dataset.dialog!)
  if (dialog instanceof HTMLDialogElement) {
    button.addEventListener('click', () => {
      button.focus()
      dialog.showModal()
    })
  }
}

for (const toggle of document.querySelectorAll<HTMLButtonElement>('button[data-password]')) {
  const input = document.getElementById(toggle.dataset.password!)
  if (input instanceof HTMLInputElement) {
    toggle.addEventListener('click', () => {
      const reveal = input.type === 'password'
      input.type = reveal ? 'text' : 'password'
      toggle.setAttribute('aria-pressed', String(reveal))
    })
  }
}

for (const form of document.querySelectorAll<HTMLFormElement>('form[data-ui-form]')) {
  const fields = form.querySelectorAll<HTMLInputElement>('input[data-field]')
  const progress = form.querySelector('progress')
  const submit = form.querySelector<HTMLButtonElement>('button[type=submit]')
  const loading = form.querySelector<HTMLElement>('[data-loading]')
  let timeout: number | undefined

  function updateProgress() {
    if (progress) progress.value = Array.from(fields).filter(field => field.value).length
  }

  function restore() {
    window.clearTimeout(timeout)
    if (submit) submit.disabled = false
    if (loading) loading.hidden = true
    updateProgress()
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
  window.addEventListener('pageshow', restore)
  form.addEventListener('submit', event => {
    if (!submit || event.defaultPrevented) return
    if (submit.disabled) {
      event.preventDefault()
      return
    }
    submit.disabled = true
    if (loading) loading.hidden = false
    timeout = window.setTimeout(restore, 10_000)
  })
}

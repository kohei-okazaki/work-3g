// 入力検証によるキャンセルを確認してから、フォーム単位で多重送信を防ぐ。
export function guardSubmissions() {
  for (const form of document.forms) {
    if (form.method === 'dialog') continue
    const loading = form.querySelector<HTMLElement>('[data-loading]')
    let locked: (HTMLButtonElement | HTMLInputElement)[] = []
    let timeout: number | undefined

    function restore() {
      window.clearTimeout(timeout)
      timeout = undefined
      for (const button of locked) button.disabled = false
      locked = []
      if (loading) loading.hidden = true
    }

    window.addEventListener('pageshow', restore)
    form.addEventListener('submit', event => {
      if (event.defaultPrevented) return
      if (timeout !== undefined) {
        event.preventDefault()
        return
      }

      locked = Array.from(form.querySelectorAll<HTMLButtonElement | HTMLInputElement>(
        'button:enabled, input[type=submit]:enabled, input[type=image]:enabled',
      )).filter(button => button.type === 'submit' || button.type === 'image')
      for (const button of locked) button.disabled = true
      if (loading) loading.hidden = false
      timeout = window.setTimeout(restore, 10_000)
    })
  }
}

export function initPasswords() {
  for (const toggle of document.querySelectorAll<HTMLInputElement | HTMLButtonElement>('[data-password]')) {
    const field = document.getElementById(toggle.dataset.password!)
    if (!(field instanceof HTMLInputElement)) continue
    const checkbox = toggle instanceof HTMLInputElement
    const update = (reveal: boolean) => {
      field.type = reveal ? 'text' : 'password'
      if (!checkbox) toggle.setAttribute('aria-pressed', String(reveal))
    }
    if (checkbox) {
      toggle.addEventListener('change', () => update(toggle.checked))
    } else {
      toggle.addEventListener('click', () => update(field.type === 'password'))
    }
    toggle.form?.addEventListener('reset', () => window.setTimeout(() => update(checkbox && toggle.checked)))
    window.addEventListener('pageshow', () => update(checkbox && toggle.checked))
  }
}

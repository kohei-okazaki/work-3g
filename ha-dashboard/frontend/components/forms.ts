// サーバー検証で項目を特定できない場合は、表示中のフォーム全体の通知を読み上げる。
export function focusFormError() {
  for (const selector of ['[data-field][aria-invalid="true"]:enabled', '[role="alert"][tabindex="-1"]']) {
    for (const target of document.querySelectorAll<HTMLElement>(selector)) {
      if (target.closest('[hidden], [inert]') || !target.getClientRects().length) continue
      target.focus()
      if (document.activeElement === target) return
    }
  }
}

// 入力検証によるキャンセルを確認してから、フォーム単位で多重送信を防ぐ。
export function guardSubmissions() {
  for (const form of document.forms) {
    // 非同期フォームは通信が終わるまで各送信処理でロックする。
    if (form.method === 'dialog' || form.hasAttribute('data-async-submit')) continue
    const loading = form.querySelector<HTMLElement>('[data-loading]')
    const delayed = form.querySelector<HTMLElement>('[data-delayed]')
    let locked: (HTMLButtonElement | HTMLInputElement)[] = []
    let timeout: number | undefined

    function restore() {
      window.clearTimeout(timeout)
      timeout = undefined
      for (const button of locked) button.disabled = false
      locked = []
      if (loading) loading.hidden = true
      if (delayed) delayed.hidden = true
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
      // 分析の待機中は再送を許可せず、長引いた場合は履歴の照会だけを案内する。
      timeout = delayed
        ? window.setTimeout(() => {
            if (loading) loading.hidden = true
            delayed.hidden = false
          }, 45_000)
        : window.setTimeout(restore, 10_000)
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

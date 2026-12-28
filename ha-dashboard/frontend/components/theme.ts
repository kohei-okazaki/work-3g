const storageKey = 'ha-dashboard.theme'

export function initTheme() {
  const root = document.documentElement
  const button = document.getElementById('theme-toggle')!

  function apply(dark: boolean) {
    const theme = dark ? 'dark' : 'light'
    if (root.dataset.theme === theme) return
    root.dataset.theme = theme
    button.setAttribute('aria-pressed', String(dark))
    button.title = dark ? 'ライトモードに切り替え' : 'ダークモードに切り替え'
    document.dispatchEvent(new Event('themechange'))
  }

  function restore() {
    try {
      apply(sessionStorage.getItem(storageKey) === 'dark')
    } catch (error) {
      if (!(error instanceof DOMException && error.name === 'SecurityError')) throw error
      // 保存が禁止されたブラウザーでは、このページの表示だけを切り替える。
      apply(root.dataset.theme === 'dark')
    }
  }

  restore()
  window.addEventListener('pageshow', event => {
    if (event.persisted) restore()
  })
  button.addEventListener('click', () => {
    apply(root.dataset.theme !== 'dark')
    try {
      sessionStorage.setItem(storageKey, root.dataset.theme!)
    } catch (error) {
      if (!(error instanceof DOMException && ['SecurityError', 'QuotaExceededError'].includes(error.name))) throw error
      button.title += '（このページのみ）'
    }
  })
  button.hidden = false
}

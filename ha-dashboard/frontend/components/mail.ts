import Mailcheck from 'mailcheck'

export function initMailSuggestion() {
  const address = document.getElementById('mailAddress')
  const suggestion = document.getElementById('suggest')
  if (!(address instanceof HTMLInputElement) || !(suggestion instanceof HTMLButtonElement)) return

  const clear = () => {
    suggestion.hidden = true
    suggestion.textContent = ''
  }
  address.form?.addEventListener('reset', clear)
  // 送信ボタンを押す瞬間に候補が現れてボタンが移動しないよう、入力時に更新する。
  const update = () => {
    clear()
    if (!address.value || !address.validity.valid) return
    Mailcheck.run({
      email: address.value,
      domains: ['gmail.com', 'yahoo.co.jp', 'ezweb.ne.jp', 'au.com', 'docomo.ne.jp',
        'i.softbank.jp', 'softbank.ne.jp', 'outlook.com', 'outlook.jp'],
      suggested({ full }) {
        suggestion.textContent = full
        suggestion.hidden = false
      },
    })
  }
  address.addEventListener('input', update)
  // 分割したスクリプトの取得中に入力済みの場合も候補を反映する。
  if (address.value) update()
  suggestion.addEventListener('click', () => {
    address.value = suggestion.textContent
    address.dispatchEvent(new Event('input', { bubbles: true }))
    address.dispatchEvent(new Event('change', { bubbles: true }))
    address.focus()
  })
}

export function initMailSuggestion() {
  const address = document.getElementById('mailAddress')
  const suggestion = document.getElementById('suggest')
  if (!(address instanceof HTMLInputElement) || !(suggestion instanceof HTMLButtonElement)) return

  const clear = () => {
    suggestion.hidden = true
    suggestion.textContent = ''
  }
  address.addEventListener('input', clear)
  address.form?.addEventListener('reset', clear)
  address.addEventListener('blur', () => {
    clear()
    Mailcheck.run({
      email: address.value,
      domains: ['gmail.com', 'yahoo.co.jp', 'ezweb.ne.jp', 'au.com', 'docomo.ne.jp',
        'i.softbank.jp', 'softbank.ne.jp', 'outlook.com', 'outlook.jp'],
      suggested({ full }) {
        suggestion.textContent = full
        suggestion.hidden = false
      },
    })
  })
  suggestion.addEventListener('click', () => {
    address.value = suggestion.textContent
    address.dispatchEvent(new Event('input', { bubbles: true }))
    address.dispatchEvent(new Event('change', { bubbles: true }))
    address.focus()
  })
}

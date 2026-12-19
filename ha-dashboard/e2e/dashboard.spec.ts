import { randomBytes } from 'node:crypto'
import { expect, test, type Locator, type Page } from '@playwright/test'

test.beforeEach(async ({ context, baseURL, page }) => {
  await page.addInitScript(() => {
    document.addEventListener('securitypolicyviolation', () => {
      document.documentElement.dataset.cspViolation = 'true'
    })
  })
  await context.route('**/*', route => new URL(route.request().url()).origin === baseURL
    ? route.continue() : route.abort())
})

function button(page: Page, name: string) {
  return page.getByRole('button', { name, exact: true })
}

function link(page: Page, name: string) {
  return page.getByRole('link', { name, exact: true })
}

async function createAccount(page: Page) {
  const email = `e2e${randomBytes(10).toString('hex')}@example.test`
  const password = randomBytes(8).toString('hex')
  await page.goto('/accountregist/input')
  await page.getByLabel('メールアドレス').fill(email)
  await page.getByLabel('パスワード', { exact: true }).fill(password)
  await page.getByLabel('確認用パスワード', { exact: true }).fill(password)
  await page.getByText('男性', { exact: true }).click()
  await page.getByLabel('誕生日').fill('1990-01-01')
  await expect(page.getByRole('progressbar')).toHaveJSProperty('value', 5)
  await page.getByLabel('目標体重').fill('60')
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: '1990/01/01' })).toBeVisible()
  await button(page, '確 定').click()
  await expect(page.getByRole('alert')).toContainText('アカウント作成が完了しました')
  return { email, password }
}

async function login(page: Page, fail = false) {
  const { email, password } = await createAccount(page)
  await page.goto('/login')
  await page.getByLabel('メールアドレス').fill(email)
  await page.getByLabel('パスワード', { exact: true }).fill(fail ? 'wrong' : password)
  await button(page, 'ログイン').click()
  if (!fail) {
    await expect(page).toHaveURL(/\/top$/)
    await expectLegacyLayout(page)
    await expect(page.getByRole('heading', { name: '最新の健康情報' })).toBeVisible()
  }
}

async function expectLegacyLayout(page: Page) {
  await expect(page.locator('link[href$="/bootstrap.min.css"]')).toHaveCount(1)
  await expect(page.locator('link[href*="/assets/common-"]')).toHaveCount(1)
  await expect(page.locator('link[href*="/assets/ui-"]')).toHaveCount(0)
  await expect(page.locator('body')).toHaveCSS('--color-brand', '')
}

async function expectFits(page: Page) {
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
}

async function openMenu(page: Page, name: string) {
  const menu = link(page, name)
  const mobile = page.viewportSize()!.width < 768
  if (mobile) {
    await expect(menu).toBeInViewport({ ratio: 1 })
    await menu.tap()
  } else {
    await menu.click()
  }
  await expect(menu).toHaveAttribute('aria-expanded', 'true')
  // スマホでは第2階層まで同時に展開する。
  if (!mobile) await link(page, '健康情報').click()
}

async function search(page: Page) {
  await openMenu(page, 'MENU')
  await link(page, '照会').click()
  await expect(page.locator('script[src*=jquery]')).toHaveCount(0)
  const end = page.locator('#toHealthInfoRegDate')
  await expect(end).toBeVisible()
  await end.fill('2099-12-31')
  await page.getByLabel('直接指定する', { exact: true }).check()
  await expect(end).toBeHidden()
  await expect(end).toHaveValue('2099-12-31')
  await button(page, 'リセット').click()
  await expect(end).toBeVisible()
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)
  await page.locator('#fromHealthInfoRegDate').fill('2000-01-01')
  await page.locator('#toHealthInfoRegDate').fill('2099-12-31')
  await button(page, '検 索').click()
  await expect(page).toHaveURL(url => url.searchParams.get('fromHealthInfoRegDate') === '2000-01-01'
    && url.searchParams.get('toHealthInfoRegDate') === '2099-12-31')
}

async function expectChart(page: Page, count: number) {
  const chart = page.locator('canvas#chart')
  await expect(chart).toBeVisible()
  await expect(chart.locator('[data-weight]')).toHaveCount(count)
  await expect(page.locator('script[src*="/js/lib/chart"], link[href*="/css/lib/chart"]')).toHaveCount(0)
  await expect.poll(() => chart.evaluate((canvas: HTMLCanvasElement) => {
    const pixels = canvas.getContext('2d')!.getImageData(0, 0, canvas.width, canvas.height)
    return pixels.data.some((value, index) => index % 4 === 3 && value > 0)
  })).toBe(true)
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)
}

async function download(page: Page, control: Locator, type: 'csv' | 'xlsx') {
  const pending = page.waitForEvent('download')
  await control.click()
  const file = await pending
  try {
    expect(file.suggestedFilename()).toMatch(new RegExp(`\\.${type}$`))
    const stream = await file.createReadStream()
    const chunks = []
    for await (const chunk of stream) chunks.push(chunk)
    const bytes = Buffer.concat(chunks)
    if (type === 'csv') {
      expect(bytes.toString().trim()).toMatch(/^\d+,170(?:\.0+)?,65(?:\.0+)?,[^\r\n]+$/)
    } else {
      expect(bytes.subarray(0, 4).toString('hex')).toBe('504b0304')
      expect(bytes.includes(Buffer.from('xl/workbook.xml'))).toBe(true)
    }
  } finally {
    await file.delete()
  }
}

test('ログインの表示・キーボード操作・登録と回復への遷移', async ({ page }) => {
  const response = await page.goto('/login')
  const policy = process.env.DASHBOARD_CSP_REPORT_ONLY === 'true'
    ? 'content-security-policy-report-only' : 'content-security-policy'
  expect(response?.headers()[policy]).toContain("style-src 'self'")
  await expect(page.locator('link[rel=stylesheet]')).toHaveCount(1)
  await expect(page.locator('link[href*="/assets/ui-"]')).toHaveCount(1)
  await expect(page.locator('body')).toHaveCSS('--color-brand', '#00776c')
  await expect(page.locator('script[src*=jquery]')).toHaveCount(0)
  await expectFits(page)
  const help = button(page, 'ヘルプ')
  await help.focus()
  await page.keyboard.press('Enter')
  const modal = page.getByRole('dialog', { name: 'ログインのヘルプ' })
  await expect(modal.getByRole('table')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(modal).toBeHidden()
  await expect(help).toBeFocused()
  await page.keyboard.press('Tab')
  const mail = page.getByLabel('メールアドレス')
  await expect(mail).toBeFocused()
  await expect(mail).toHaveCSS('outline-width', '3px')
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)
  for (const [name, path] of [['ユーザ作成', '/accountregist/input'],
    ['パスワードを忘れた場合', '/accountrecovery/index']] as const) {
    await link(page, name).click()
    await expect(page).toHaveURL(path)
    await expectLegacyLayout(page)
    await expectFits(page)
    await page.goBack()
    await expect(button(page, 'ログイン')).toBeEnabled()
  }
})

test('ログインの入力進捗・パスワード表示と不正入力の送信抑止', async ({ page }) => {
  let posts = 0
  page.on('request', request => {
    if (request.method() === 'POST') posts++
  })
  await page.goto('/login')
  const progress = page.getByRole('progressbar')
  const submit = button(page, 'ログイン')
  const mail = page.getByLabel('メールアドレス')
  const password = page.getByLabel('パスワード', { exact: true })
  await expect(progress).toHaveJSProperty('value', 0)
  await submit.click()
  await expect(mail).toHaveAttribute('aria-invalid', 'true')
  await expect(page.locator('#mailAddress-error')).toContainText('入力してください')
  await mail.fill('invalid@example')
  await expect(progress).toHaveJSProperty('value', 1)
  await password.fill('test')
  await expect(progress).toHaveJSProperty('value', 2)
  const toggle = button(page, 'パスワードを表示')
  await toggle.click()
  await expect(password).toHaveAttribute('type', 'text')
  await toggle.click()
  await expect(password).toHaveAttribute('type', 'password')
  await submit.click()
  await expect(page.locator('#mailAddress-error')).toContainText('メールアドレスが正しくありません')
  await mail.fill('valid@example.test')
  await expect(page.locator('#mailAddress-error')).toBeHidden()
  // 実際の送信直前で止め、履歴復帰までの状態を確認する。
  await page.locator('#loginForm').evaluate((form: HTMLFormElement) => {
    form.addEventListener('submit', event => event.preventDefault(), { once: true })
    form.requestSubmit()
  })
  await expect(submit).toBeDisabled()
  await expect(page.locator('[data-loading]')).toBeVisible()
  await page.evaluate(() => window.dispatchEvent(new Event('pageshow')))
  await expect(page.locator('[data-loading]')).toBeHidden()
  await password.clear()
  await expect(progress).toHaveJSProperty('value', 1)
  await expect(submit).toBeEnabled()
  expect(posts).toBe(0)
})

test('メール候補・パスワード表示・二重送信防止と再送信', async ({ page }) => {
  await page.goto('/accountregist/input')
  await expect(page.locator('script[src*=jquery], script[src*=bootstrap]')).toHaveCount(0)
  const mail = page.locator('#mailAddress')
  const suggestion = page.locator('#suggest')
  await mail.fill('demo@gmial.com')
  await mail.blur()
  await expect(suggestion).toHaveText('demo@gmail.com')
  await suggestion.click()
  await expect(mail).toHaveValue('demo@gmail.com')
  await expect(suggestion).toBeHidden()
  await page.locator('#password-check').check()
  await expect(page.locator('#password')).toHaveAttribute('type', 'text')
  await expect(page.locator('#confirmPassword')).toHaveAttribute('type', 'password')
  await button(page, 'リセット').click()
  await expect(page.locator('#password')).toHaveAttribute('type', 'password')
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)

  // 送信処理の後で通信だけを止め、連続 submit と履歴復帰時の再送を確認する。
  const form = page.locator('#userRegistForm')
  const attempt = () => form.evaluate((element: HTMLFormElement) => {
    let blocked = false
    element.addEventListener('submit', event => {
      blocked = event.defaultPrevented
      event.preventDefault()
    }, { once: true })
    element.dispatchEvent(new SubmitEvent('submit', { bubbles: true, cancelable: true }))
    return blocked
  })
  expect(await attempt()).toBe(false)
  await expect(button(page, '確 認')).toBeDisabled()
  expect(await attempt()).toBe(true)
  await page.evaluate(() => window.dispatchEvent(new Event('pageshow')))
  expect(await attempt()).toBe(false)
  await expect(button(page, '確 認')).toBeEnabled({ timeout: 15_000 })
  await page.setViewportSize({ width: page.viewportSize()!.width, height: 540 })
  await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight))
  await button(page, 'ページ先頭へ戻る').click()
  await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(0)
  await expect(page.locator('#appTitle')).toBeFocused()
})

test('未認証の保護画面とログイン失敗', async ({ page }) => {
  for (const path of ['/top', '/healthinfo/input', '/healthinforeference/index']) {
    await page.goto(path)
    await expect(page).toHaveURL(/\/login(?:\?.*)?$/)
    await expect(button(page, 'ログイン')).toBeVisible()
  }
  await login(page, true)
  await expect(page.getByRole('alert')).toContainText('パスワードが一致しません')
  await page.goto('/top')
  await expect(page).toHaveURL(/\/login(?:\?.*)?$/)
})

test('未登録のTOP・メニューとモーダル・CSRF・ログアウト', async ({ page, viewport }) => {
  await login(page)
  await expect(page.getByRole('alert')).toContainText('本日の健康情報が未登録です')
  await expect(page.locator('canvas#chart')).toHaveCount(0)
  await expect(page.getByText('健康情報が未登録です。', { exact: true })).toBeVisible()
  await expect(link(page, '健康情報 登録')).toHaveAttribute('href', '/healthinfo/input')
  await expect(link(page, 'ホーム').locator('svg.lucide-house')).toHaveAttribute('aria-hidden', 'true')
  await expect(link(page, 'お知らせ').locator('svg.lucide-bell')).toBeVisible()
  await expectFits(page)
  await page.goto('/accountsetting/input')
  await expect(page.locator('#birthDate')).toHaveAttribute('type', 'date')
  await expect(page.locator('#birthDate')).toHaveValue('1990-01-01')
  await search(page)
  await expect(page.getByText('健康情報の登録がありません', { exact: true })).toBeVisible()
  await expect(page.locator('canvas#chart')).toHaveCount(0)
  await page.goto('/login')
  await button(page, 'メニュー').click()
  await button(page, 'BMI').click()
  await expect(page.getByRole('dialog', { name: 'BMIについて' }).getByRole('table')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(button(page, 'BMI')).toBeFocused()
  await page.keyboard.press('Escape')
  await link(page, 'ホーム').click()
  await expectLegacyLayout(page)
  await expect(page.locator('script[src*=jquery], script[src*=bootstrap]')).toHaveCount(0)
  if (viewport!.width >= 768) {
    const menu = link(page, 'MENU')
    await menu.hover()
    await expect(menu).toHaveAttribute('aria-expanded', 'true')
    await expect(link(page, '健康情報')).toBeVisible()
    await menu.click()
    await menu.click()
    await expect(menu).toHaveAttribute('aria-expanded', 'false')
    await expect(page.locator('#features-health')).toBeHidden()
  }
  await openMenu(page, 'その他')
  await link(page, 'BMI').click()
  const dialog = page.getByRole('dialog')
  await expect(dialog.getByRole('heading', { name: 'BMIについて' })).toBeVisible()
  await expect(dialog).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(dialog).toBeHidden()
  await expect(link(page, 'BMI')).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(link(page, 'その他')).toHaveAttribute('aria-expanded', 'false')
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)
  await openMenu(page, 'MENU')
  await expect(link(page, '入力')).toBeInViewport()
  await expect(link(page, '一括')).toBeVisible({ visible: viewport!.width >= 768 })
  await link(page, '入力').click()
  await expect(page).toHaveURL(/\/healthinfo\/input$/)
  expect((await page.request.post('/logout', { maxRedirects: 0 })).status()).toBe(403)
  await page.goto('/top')
  await button(page, 'ログアウト').click()
  await expect(page.getByRole('alert')).toContainText('ログアウトしました')
  await page.goto('/top')
  await expect(page).toHaveURL(/\/login(?:\?.*)?$/)
})

test('お知らせと計算の説明を画面内で開閉する', async ({ page }) => {
  await login(page)
  await page.goto('/news/list')
  const title = page.getByRole('button', { name: /テスト用のお知らせ/ })
  const detail = page.locator('strong').filter({ hasText: '詳細本文' })
  await expect(title).toHaveAttribute('aria-expanded', 'false')
  await title.click()
  await expect(title).toHaveAttribute('aria-expanded', 'true')
  await expect(detail).toBeVisible()
  await title.press('Space')
  await expect(detail).toBeHidden()
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)
  await page.goto('/caloriecalc/index')
  await expect(page.getByRole('progressbar')).toHaveJSProperty('max', 4)
  const trigger = link(page, '生活活動代謝について')
  await trigger.click()
  const dialog = page.getByRole('dialog', { name: '生活活動代謝について' })
  await expect(dialog).toBeVisible()
  await dialog.locator('.modal-footer button').click()
  await expect(dialog).toBeHidden()
  await expect(trigger).toBeFocused()
  await expect(page.locator('html[data-csp-violation]')).toHaveCount(0)
  await page.goto('/breathingcapacity/index')
  await expect(page.locator('script[src*=jquery], script[src*=mprogress]')).toHaveCount(0)
  const progress = page.getByRole('progressbar')
  await expect(progress).toHaveJSProperty('value', 1)
  const height = page.locator('#height')
  await height.fill('abc')
  const calculate = button(page, '計 算')
  let posts = 0
  page.on('request', request => {
    if (request.method() === 'POST') posts++
  })
  await calculate.click()
  await expect(height).toHaveAttribute('aria-invalid', 'true')
  await expect(page.locator('#height-error')).toContainText('半角数字')
  await expect(calculate).toBeEnabled()
  await height.fill('170.50')
  await expect(page.locator('#height-error')).toBeHidden()
  await expect(progress).toHaveJSProperty('value', 2)
  await page.locator('#age').clear()
  await calculate.click()
  await expect(page.locator('#age-error')).toContainText('入力してください')
  expect(posts).toBe(0)
  await button(page, 'リセット').click()
  await expect(progress).toHaveJSProperty('value', 1)
  await expect(page.locator('#age-error')).toBeHidden()
  // 数値の範囲はサーバーで検証する。
  await height.fill('300.01')
  await calculate.click()
  await expect(page.locator('#height-error')).toContainText('身長は0~300で入力してください')
  expect(posts).toBe(1)
})

test('入力エラー・確認から戻る・登録・グラフ・照会と本人限定の詳細・出力', async ({ page, viewport }) => {
  await login(page)
  await page.getByRole('alert').getByRole('link').click()
  const height = page.getByLabel('身長', { exact: true })
  const weight = page.getByLabel('体重', { exact: true })
  const progress = page.getByRole('progressbar')
  await expect(progress).toHaveJSProperty('value', 0)
  await height.fill('301')
  await expect(progress).toHaveJSProperty('value', 1)
  await weight.fill('64')
  await expect(progress).toHaveJSProperty('value', 2)
  await height.clear()
  await expect(progress).toHaveJSProperty('value', 1)
  await weight.clear()
  await expect(progress).toHaveJSProperty('value', 0)
  await height.fill('301')
  await weight.fill('64')
  await button(page, '確 認').click()
  await expect(page.getByText('身長が不正な値です')).toBeVisible()
  await expect(progress).toHaveJSProperty('value', 2)
  await expect(height).toHaveValue('301')
  await expect(weight).toHaveValue('64')
  // エラー応答は POST。履歴の再送信に依存せず、通常の入力画面から戻る操作を検証する。
  await page.goto('/healthinfo/input')
  await height.fill('170')
  await weight.fill('64')
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: '64 kg' })).toBeVisible()
  // 戻るボタンのイベントを登録する module スクリプトの実行完了を待つ。
  await page.waitForLoadState('domcontentloaded')
  await button(page, '戻 る').click()
  await expect(page).toHaveURL(/\/healthinfo\/input$/)
  await expect(height).toBeEditable()
  await height.fill('170')
  await weight.fill('65')
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: '65 kg' })).toBeVisible()
  await button(page, '確 定').click()
  await expect(page.getByRole('heading', { name: '健康情報入力完了' })).toBeVisible()
  const mobile = viewport!.width < 768
  for (const type of ['csv', 'xlsx'] as const) {
    const control = page.locator(`form[action="/healthinfo/${type === 'csv' ? 'csv' : 'excel'}download"] button[type=submit]`)
    await expect(control.locator('svg.lucide')).toHaveCount(1)
    if (mobile) await expect(control).toBeHidden()
    else await download(page, control, type)
  }
  await link(page, 'トップへ戻る').click()
  await expect(page.getByText('65.000', { exact: true })).toBeVisible()
  await expect(page.getByRole('alert')).toHaveCount(0)
  await expectChart(page, 1)
  const point = page.locator('#chart [data-label]')
  await expect(point).toHaveAttribute('data-weight', '65.000')
  await expect(point).toHaveAttribute('data-bmi', '22.491')
  await expect(point).toHaveAttribute('data-standard-weight', '63.580')
  // resize 前の描画内容を成功と判定しないよう、canvas の実寸が変わるまで待つ。
  const chartWidth = () => page.locator('#chart').evaluate(canvas => canvas.clientWidth)
  const initialWidth = await chartWidth()
  await page.setViewportSize({ width: mobile ? 1024 : 390, height: 844 })
  if (mobile) await expect.poll(chartWidth).toBeGreaterThan(initialWidth)
  else await expect.poll(chartWidth).toBeLessThan(initialWidth)
  await expectChart(page, 1)
  await page.setViewportSize(viewport!)
  await expect.poll(chartWidth).toBe(initialWidth)
  await expectChart(page, 1)
  await expectFits(page)
  await search(page)
  await expect(link(page, '詳細')).toHaveCount(1)
  await expectChart(page, 1)
  if (mobile) {
    await expect(page.locator('#csv-download')).toBeHidden()
    await expect(page.locator('#excel-download')).toBeHidden()
  } else {
    await download(page, page.locator('#csv-download'), 'csv')
    await download(page, page.locator('#excel-download'), 'xlsx')
  }
  await link(page, '詳細').click()
  await expect(page.getByRole('heading', { name: /健康情報詳細/ })).toBeVisible()
  await expect(page.getByRole('cell', { name: '65.000' })).toBeVisible()
  const detail = page.url()
  await button(page, 'ログアウト').click()
  await login(page)
  await page.goto(detail)
  await expect(page.getByRole('alert')).toContainText('健康情報IDの指定が不正')
  await expect(page.getByRole('cell')).toHaveCount(0)
})

test('本人のCSVを一括登録して照会', async ({ page, viewport }) => {
  await login(page)
  const user = await page.getByText(/ユーザID\s*:/).textContent()
  const id = user!.match(/\d+/)![0]
  if (viewport!.width < 768) {
    // スマホ幅ではメニューにないため、直接アクセス時の動作を確認する。
    await page.goto('/healthinfofile/input')
  } else {
    await openMenu(page, 'MENU')
    await link(page, '一括').click()
  }
  await expect(page.locator('script[src*=jquery]')).toHaveCount(0)
  await button(page, 'アップロード').click()
  await expect(page.locator('#multipartFile-error')).toContainText('ファイルを選択してください')
  await expect(button(page, 'アップロード')).toBeEnabled()
  await page.getByLabel('ファイルを選択').setInputFiles({
    name: 'batch.csv', mimeType: 'text/csv',
    buffer: Buffer.from(`${id},170,64\r\n${id},170,65`),
  })
  await expect(page.locator('#multipartFile-error')).toBeHidden()
  await button(page, 'アップロード').click()
  await expect(page.getByText('登録件数 2')).toBeVisible()
  await button(page, '確 定').click()
  await expect(page.getByRole('heading', { name: '健康情報一括登録完了' })).toBeVisible()
  await search(page)
  await expect(link(page, '詳細')).toHaveCount(2)
  await expectChart(page, 2)
  for (const value of ['64.000', '65.000']) {
    await expect(page.getByRole('cell', { name: value })).toBeVisible()
  }
})

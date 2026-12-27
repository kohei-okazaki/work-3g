import { randomBytes } from 'node:crypto'
import { readFile } from 'node:fs/promises'
import { join } from 'node:path'
import { expect, test as base, type Locator, type Page } from '@playwright/test'

declare function recordCspViolation(): Promise<void>

const reportOnly = process.env.DASHBOARD_CSP_REPORT_ONLY === 'true'
const enforced = 'content-security-policy'
const preview = 'content-security-policy-report-only'

function checkHeaders(headers: Record<string, string>) {
  expect.soft(headers[reportOnly ? preview : enforced]).toContain("style-src 'self'")
  expect.soft(headers[reportOnly ? enforced : preview]).toBeUndefined()
  expect.soft(headers['cache-control']).toContain('no-store')
  expect.soft(headers['referrer-policy']).toBe('no-referrer')
  expect.soft(headers['permissions-policy']).toBe('camera=(), microphone=(), geolocation=()')
  expect.soft(headers['x-frame-options']).toBe('DENY')
  expect.soft(headers['x-content-type-options']).toBe('nosniff')
  expect.soft(headers['strict-transport-security']).toBeUndefined()
}

const test = base.extend({
  page: async ({ context, baseURL, browserName, page }, use) => {
    // 遷移前の違反も検知する。URL、例外本文、入力値はブラウザーから収集しない。
    let violations = 0
    let errors = 0
    let externalRequests = 0
    await page.exposeFunction('recordCspViolation', () => { violations++ })
    await page.addInitScript(() => {
      document.addEventListener('securitypolicyviolation', () => {
        void recordCspViolation()
      })
    })
    page.on('pageerror', () => { errors++ })
    context.on('response', response => {
      if (response.request().resourceType() === 'document') {
        // WebKit のリダイレクトで公開されないヘッダーは、追従しない直接要求で確認する。
        if (browserName === 'webkit' && [302, 303].includes(response.status())) {
          expect.soft(response.headers()['cache-control']).toContain('no-store')
          expect.soft(response.headers()['referrer-policy']).toBe('no-referrer')
        } else {
          checkHeaders(response.headers())
        }
      }
      if (new URL(response.url()).pathname.startsWith('/static/')) {
        expect.soft(response.status(), '静的資材の取得').toBeLessThan(400)
      }
    })
    await context.route('**/*', route => {
      if (new URL(route.request().url()).origin === baseURL) return route.continue()
      externalRequests++
      return route.abort()
    })
    await use(page)
    expect(violations, 'CSP 違反').toBe(0)
    expect(errors, 'ページ例外').toBe(0)
    expect(externalRequests, '外部への通信').toBe(0)
  },
})

function button(page: Page, name: string) {
  return page.getByRole('button', { name, exact: true })
}

function link(page: Page, name: string) {
  return page.getByRole('link', { name, exact: true })
}

async function createDashboardUser(page: Page) {
  const email = `e2e${randomBytes(10).toString('hex')}@example.test`
  const password = randomBytes(8).toString('hex') + '🌸'.repeat(56)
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
  await expectLayout(page)
  const mailbox = process.env.DASHBOARD_MAILBOX
  if (!mailbox) throw new Error('テスト用メールボックスが未設定です')
  await page.getByLabel('確認コード（8桁）').fill(await readFile(join(mailbox, email), 'utf8'))
  await button(page, '確 定').click()
  await expect(page.getByRole('alert')).toContainText('メールアドレスの確認が完了しました')
  await expectLayout(page)
  return { email, password }
}

async function login(page: Page, fail = false) {
  const dashboardUser = await createDashboardUser(page)
  await signIn(page, dashboardUser.email, dashboardUser.password, fail)
  return dashboardUser
}

async function signIn(page: Page, email: string, password: string, fail = false) {
  await page.goto('/login')
  await page.getByLabel('メールアドレス').fill(email)
  await page.getByLabel('パスワード', { exact: true }).fill(fail ? 'wrong' : password)
  await button(page, 'ログイン').click()
  if (!fail) {
    await expect(page).toHaveURL(/\/top$/)
    await expectLayout(page)
    await expect(page.getByRole('heading', { name: '今日の健康記録' })).toBeVisible()
  }
}

async function expectLayout(page: Page) {
  await expect(page.locator('link[rel=stylesheet]')).toHaveCount(1)
  await expect(page.locator('link[href*=bootstrap], link[href*="/assets/common-"], script[src*=bootstrap]')).toHaveCount(0)
  await expect(page.locator('link[href*="/assets/ui-"]')).toHaveCount(1)
  await expect(page.locator('body')).toHaveCSS('--color-brand', new URL(page.url()).pathname === '/top' ? '#007c70' : '#00776c')
  await expect(page.getByRole('main')).toHaveCount(1)
  await expectFits(page)
}

async function expectFits(page: Page) {
  const viewport = page.viewportSize()!
  const widths = test.info().project.name === 'chromium-desktop'
    ? [320, 374, 375, 376, 390, 430, 576, 639, 640, 641, 767, 768, 769, 1023, 1024, 1025, 1280, 1920, viewport.width]
    : [viewport.width]
  for (const width of widths) {
    if (width !== page.viewportSize()!.width) await page.setViewportSize({ width, height: viewport.height })
    await expect.poll(() => page.evaluate(() =>
      document.documentElement.scrollWidth <= window.innerWidth), { message: `横幅 ${width}px` }).toBe(true)
  }
}

async function openMenu(page: Page) {
  const menu = page.locator('button[aria-controls=menu]')
  if (test.info().project.use.hasTouch) await menu.tap()
  else await menu.click()
  await expect(menu).toHaveAttribute('aria-expanded', 'true')
  const dialog = page.getByRole('dialog', { name: 'メニュー' })
  await expect(dialog).toBeVisible()
  return dialog
}

async function logout(page: Page) {
  await openMenu(page)
  await button(page, 'ログアウト').click()
}

async function search(page: Page) {
  const menu = await openMenu(page)
  await menu.getByRole('link', { name: '健康情報照会' }).click()
  await expect(page.locator('script[src*=jquery]')).toHaveCount(0)
  const end = page.locator('#toHealthInfoRegDate')
  await expect(end).toBeVisible()
  await expectLayout(page)
  await end.fill('2099-12-31')
  await page.getByLabel('1日を指定', { exact: true }).check()
  await expect(end).toBeHidden()
  await expect(end).toBeDisabled()
  await expect(end).toHaveValue('2099-12-31')
  await button(page, 'リセット').click()
  await expect(end).toBeVisible()
  await expect(end).toBeEnabled()
  await page.locator('#fromHealthInfoRegDate').fill('2000-01-01')
  await page.locator('#toHealthInfoRegDate').fill('2099-12-31')
  await button(page, '検 索').click()
  await expect(page).toHaveURL(url => url.searchParams.get('fromHealthInfoRegDate') === '2000-01-01'
    && url.searchParams.get('toHealthInfoRegDate') === '2099-12-31')
}

async function expectChart(page: Page, count: number) {
  const chart = page.locator('canvas#chart')
  await expect(chart).toBeVisible()
  await expect(chart).toHaveAccessibleName('体重・BMI・標準体重・体組成の推移')
  await expect(page.locator('#chart-data [data-weight]')).toHaveCount(count)
  await chart.scrollIntoViewIfNeeded()
  await expect(page.locator('script[src*="/js/lib/chart"], link[href*="/css/lib/chart"]')).toHaveCount(0)
  await expect.poll(() => chart.evaluate((canvas: HTMLCanvasElement) => {
    if (Math.abs(canvas.width / window.devicePixelRatio - canvas.clientWidth) > 1) return false
    const pixels = canvas.getContext('2d')!.getImageData(0, 0, canvas.width, canvas.height)
    return pixels.data.some((value, index) => index % 4 === 3 && value > 0)
  })).toBe(true)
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
  const optionalScripts: string[] = []
  page.on('request', request => {
    const path = new URL(request.url()).pathname
    if (/\/assets\/(mail|health-chart)-/.test(path)) optionalScripts.push(path)
  })
  await page.goto('/login')
  await expect(page.locator('link[rel=stylesheet]')).toHaveCount(1)
  await expect(page.locator('link[href*="/assets/ui-"]')).toHaveCount(1)
  await expect(page.locator('body')).toHaveCSS('--color-brand', '#00776c')
  await expect(page.locator('script[src*=jquery]')).toHaveCount(0)
  await expectFits(page)
  await page.keyboard.press('Tab')
  await expect(link(page, '本文へ移動')).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('main')).toBeFocused()
  const help = button(page, 'ヘルプ')
  await help.focus()
  await page.keyboard.press('Enter')
  const modal = page.getByRole('dialog', { name: 'ログインのヘルプ' })
  await expect(modal.getByRole('button', { name: '閉じる' })).toBeFocused()
  await expect(modal.getByRole('table')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(modal).toBeHidden()
  await expect(help).toBeFocused()
  await page.keyboard.press('Tab')
  const mail = page.getByLabel('メールアドレス')
  await expect(mail).toBeFocused()
  await expect(mail).toHaveCSS('outline-width', '3px')
  expect(optionalScripts).toEqual([])
  for (const [name, path] of [['ユーザ作成', '/accountregist/input'],
    ['パスワードを忘れた場合', '/accountrecovery/index']] as const) {
    await link(page, name).click()
    await expect(page).toHaveURL(path)
    await expectLayout(page)
    await page.goBack()
    await expect(button(page, 'ログイン')).toBeEnabled()
  }
})

test('表示モードをタブ内で保持し、保存できない場合も切り替えられる', async ({ page, context }) => {
  await page.goto('/login')
  const toggle = button(page, 'ダークモード')
  const mail = page.getByLabel('メールアドレス')
  await expect(toggle).toHaveAttribute('aria-pressed', 'false')
  await expect(toggle.locator('svg.lucide-moon')).toBeVisible()
  await expect(toggle.locator('svg.lucide-sun')).toBeHidden()
  await mail.fill('theme@example.test')
  await toggle.press('Space')
  await expect(toggle).toHaveAttribute('aria-pressed', 'true')
  await expect(toggle.locator('svg.lucide-sun')).toBeVisible()
  await expect(toggle.locator('svg.lucide-moon')).toBeHidden()
  await expect(mail).toHaveValue('theme@example.test')
  await expect(page.locator('html')).toHaveCSS('color-scheme', 'dark')
  for (const surface of [page.getByRole('banner'), page.locator('.ui-panel'), mail]) {
    await expect(surface).toHaveCSS('background-color', 'rgb(23, 44, 48)')
  }
  await button(page, 'ヘルプ').click()
  await expect(page.getByRole('dialog')).toHaveCSS('background-color', 'rgb(23, 44, 48)')
  await page.keyboard.press('Escape')
  await expectFits(page)
  // 登録画面の遅延読み込みを再読み込みで中断せず、表示モードの復元を検証する。
  const [mailScript] = await Promise.all([
    page.waitForResponse(/\/assets\/mail-[^/]+\.js$/),
    link(page, 'ユーザ作成').click(),
  ])
  await expect(toggle).toHaveAttribute('aria-pressed', 'true')
  expect(await mailScript.finished()).toBeNull()
  await page.reload()
  await expect(toggle).toHaveAttribute('aria-pressed', 'true')

  const fresh = await context.newPage()
  await fresh.goto('/login')
  await expect(button(fresh, 'ダークモード')).toHaveAttribute('aria-pressed', 'false')
  await fresh.close()
  if (test.info().project.use.hasTouch) await toggle.tap()
  else await toggle.press('Enter')
  await page.goBack()
  await expect(toggle).toHaveAttribute('aria-pressed', 'false')
  await expect(mail).toHaveCSS('background-color', 'rgb(255, 255, 255)')

  await page.addInitScript(() => {
    Object.defineProperty(window, 'sessionStorage', {
      get() { throw new DOMException('Storage blocked', 'SecurityError') },
    })
  })
  await page.reload()
  await toggle.click()
  await expect(page.locator('html')).toHaveCSS('color-scheme', 'dark')
  await expect(button(page, 'ログイン')).toBeEnabled()
})

test('ログインの入力進捗・パスワード表示と不正入力の送信抑止', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' })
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
  await expect(mail).toHaveAccessibleDescription(/入力してください/)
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
  await expect(page.locator('[data-loading] .block')).toHaveCSS('animation-name', 'none')
  await page.evaluate(() => window.dispatchEvent(new Event('pageshow')))
  await expect(page.locator('[data-loading]')).toBeHidden()
  await password.clear()
  await expect(progress).toHaveJSProperty('value', 1)
  await expect(submit).toBeEnabled()
  expect(posts).toBe(0)
})

test('メール候補・パスワード表示と一致確認・二重送信防止と再送信', async ({ page }) => {
  await page.goto('/accountregist/input')
  await expect(page.locator('script[src*=jquery], script[src*=bootstrap]')).toHaveCount(0)
  const mail = page.locator('#mailAddress')
  const suggestion = page.locator('#suggest')
  await mail.fill('demo@gmial.com')
  await expect(suggestion).toHaveText('demo@gmail.com')
  await mail.blur()
  await expect(suggestion).toBeVisible()
  await suggestion.click()
  await expect(mail).toHaveValue('demo@gmail.com')
  await expect(suggestion).toBeHidden()
  await page.locator('#password-check').check()
  await expect(page.locator('#password')).toHaveAttribute('type', 'text')
  await expect(page.locator('#confirmPassword')).toHaveAttribute('type', 'password')
  await button(page, 'リセット').click()
  await expect(page.locator('#password')).toHaveAttribute('type', 'password')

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

  await mail.fill('new@example.test')
  await page.locator('#password').fill('Example123-テスト用入力')
  await page.locator('#confirmPassword').fill('example123-テスト用入力')
  await page.getByText('男性', { exact: true }).click()
  await page.getByLabel('誕生日').fill('1990-01-01')
  await page.getByLabel('目標体重').fill('60')
  await button(page, '確 認').click()
  await expect(page.locator('#confirmPassword-error')).toHaveText('パスワードと確認用パスワードが一致しません。')
  await expect(page.locator('#confirmPassword')).toBeFocused()
  await expect(page.locator('#password')).toHaveValue('')
  await expect(page.locator('#confirmPassword')).toHaveValue('')
  await expect(mail).toHaveValue('new@example.test')
})

test('同名の食品を調理状態で選び、可食部の重量を変更して検索結果に戻る', async ({ page }) => {
  await login(page)
  const menu = await openMenu(page)
  await menu.getByRole('link', { name: '食品検索' }).click()
  await page.getByLabel('食品名').fill('ごはん')
  await page.getByLabel('食品群').selectOption('01')
  await button(page, '検索').click()
  await expect(page.getByText('01001 ・ 試験食品群')).toBeVisible()
  await expect(page.getByText('焼き')).toBeVisible()
  await expectFits(page)
  await page.getByRole('link', { name: /試験ごはん.*炊き/ }).click()
  await page.getByLabel('可食部の重量（g）').fill('150')
  await button(page, '換算する').click()
  const energy = page.getByRole('row', { name: /エネルギー/ })
  await expect(energy.getByRole('cell')).toHaveText(['150 kcal', '225 kcal'])
  await expect(page.getByRole('row', { name: /脂質/ }).getByRole('cell')).toHaveText(['微量', '微量'])
  await expect(page.getByRole('row', { name: /食物繊維/ }).getByRole('cell')).toHaveText(['未測定', '未測定'])
  await expect(page.getByText('出典：試験用成分表')).toBeVisible()
  await expect(page.getByRole('link', { name: '試験版' })).toHaveAttribute('href', 'https://example.test/foods')
  await expectFits(page)
  await link(page, '検索結果に戻る').click()
  await expect(page.getByLabel('食品名')).toHaveValue('ごはん')
  await expect(page.getByLabel('食品群')).toHaveValue('01')
  await page.getByRole('link', { name: /試験ごはん.*焼き/ }).click()
  await button(page, 'この食品で食事を入力').click()
  await expect(page.getByRole('heading', { name: '食事登録', exact: true })).toBeVisible()
  await expect(page.getByLabel('1食の摂取カロリー')).toHaveText('180 kcal')
})

test('食事を複数食品で登録し、履歴を編集・再利用・削除する', async ({ page }) => {
  await login(page)
  const menu = await openMenu(page)
  await menu.getByRole('link', { name: '食事履歴' }).click()
  await expect(page.getByText('この期間の食事はありません')).toBeVisible()
  await link(page, '食事を記録').click()
  await page.getByLabel('食事区分').selectOption('LUNCH')
  await page.getByLabel('メモ（任意）').fill('試験用')
  await button(page, '食品を検索して追加').click()
  await page.getByRole('link', { name: /試験ごはん.*炊き/ }).click()
  await page.getByLabel('可食部の重量（g）').fill('150')
  await button(page, '食事に追加').click()
  await expect(page.getByLabel('メモ（任意）')).toHaveValue('試験用')
  await button(page, 'よく利用する食品に登録').click()
  await expect(page.getByRole('alert')).toContainText('登録しました')
  await button(page, '食品を検索して追加').click()
  await page.getByRole('link', { name: /試験うどん.*ゆで/ }).click()
  await button(page, '食事に追加').click()
  await expect(page.getByLabel('1食の摂取カロリー')).toHaveText('320 kcal')
  await expectFits(page)
  await button(page, '食事内容を確認').click()
  await expect(page.getByRole('heading', { name: '食事内容の確認' })).toBeVisible()
  await button(page, '食事を保存').click()
  const meals = page.getByRole('article')
  await expect(meals).toHaveCount(1)
  await meals.getByText('明細とメモを見る').click()
  await expect(meals.getByText('試験用', { exact: true })).toBeVisible()
  await expectFits(page)
  await link(page, '編集する').click()
  await button(page, '外す').first().click()
  await button(page, '食事内容を確認').click()
  await button(page, '食事を保存').click()
  await link(page, '再利用する').click()
  await expect(page.getByLabel('メモ（任意）')).toHaveValue('')
  await page.getByText('よく利用する食品', { exact: true }).click()
  await button(page, '追加').click()
  await button(page, '食事内容を確認').click()
  await button(page, '食事を保存').click()
  await expect(meals).toHaveCount(2)
  await meals.first().getByText('食事を削除').click()
  await button(page, '削除を確定').click()
  await expect(meals).toHaveCount(1)
  await expect(meals.getByRole('listitem').getByText('試験うどん', { exact: true })).toBeVisible()
})

test('運動履歴から筋トレと歩数を記録し、分析・再利用・編集・削除する', async ({ page }) => {
  await login(page)
  const menu = await openMenu(page)
  await menu.getByRole('link', { name: '運動・筋トレ' }).click()
  await expect(page.getByText('該当する運動記録がありません。')).toBeVisible()
  await link(page, 'トレーニング登録').click()
  await expectFits(page)
  const first = page.locator('[data-entry]').first()
  await first.getByLabel('時間（分）').fill('20')
  await first.getByLabel('重量（kg）').fill('60')
  await first.getByLabel('回数').fill('5')
  await button(page, '＋ セットを追加').click()
  await expect(first.getByLabel('重量（kg）').last()).toHaveValue('60')
  await first.getByLabel('重量（kg）').last().fill('50')
  await first.getByLabel('回数').last().fill('8')
  await button(page, '＋ セットを追加').click()
  await first.getByRole('button', { name: 'セットを外す' }).last().click()
  await button(page, '＋ 種目を追加').click()
  const walk = page.locator('[data-entry]').last()
  await walk.locator('[name=exercise]').selectOption({ label: 'ウォーキング ・ ウォーキング' })
  await walk.getByLabel('時間（分）').fill('15')
  await walk.getByLabel('歩数（任意）').fill('1500')
  await walk.getByLabel('消費量（kcal・任意）').fill('45')
  await walk.getByLabel('カロリー区分').selectOption('ESTIMATED')
  await button(page, '運動を記録する').click()
  await expect(page.getByRole('heading', { name: '運動詳細' })).toBeVisible()
  await expect(page.getByText('1500 歩')).toBeVisible()
  await expect(page.getByText(/kcal（推定）/)).toBeVisible()
  const original = page.url()
  await link(page, 'この内容で新規登録').click()
  await expect(first.getByLabel('回数').last()).toHaveValue('8')
  await expect(first.locator('[data-previous]')).toContainText('60 kg × 5 回')
  await button(page, '運動を記録する').click()
  await expect(page.getByRole('heading', { name: '運動詳細' })).toBeVisible()
  expect(page.url()).not.toBe(original)
  await link(page, '記録を編集').click()
  await page.getByLabel('メモ（任意）').fill('セット確認')
  await button(page, '変更を保存する').click()
  await expect(page.getByText('セット確認')).toBeVisible()
  await page.getByText('記録を削除', { exact: true }).click()
  await button(page, '削除を確定する').click()
  await link(page, 'トレーニング分析').click()
  await expect(page.getByText('700.00', { exact: true }).first()).toBeVisible()
  await expect(page.getByText('70.0 kg', { exact: true })).toBeVisible()
  await expectFits(page)
  await expect(page.locator('canvas[data-chart=workout]')).toHaveCount(8)
  for (const canvas of await page.locator('canvas[data-chart=workout]').all()) {
    await canvas.scrollIntoViewIfNeeded()
    await expect(canvas).toHaveAttribute('height', /^[1-9]\d*$/)
    await expect(canvas).toBeVisible()
  }
  await link(page, '運動履歴に戻る').click()
  await link(page, '運動登録').click()
  await page.getByText('自分の種目を追加').click()
  await page.getByLabel('種目名（器具を含めて区別）').fill('水泳')
  await button(page, '種目を保存して使う').click()
  await expect(first.locator('[name=exercise] option:checked')).toHaveText('水泳')
  await first.getByLabel('時間（分）').fill('10')
  await button(page, '運動を記録する').click()
  await expect(page.getByRole('heading', { name: '水泳' })).toBeVisible()
})

test('未認証の保護画面とログイン失敗', async ({ page }) => {
  const redirect = await page.request.get('/top', { maxRedirects: 0 })
  expect(redirect.status()).toBe(302)
  checkHeaders(redirect.headers())
  for (const path of ['/top', '/healthinfo/input', '/healthinforeference/index']) {
    await page.goto(path)
    await expect(page).toHaveURL(/\/login(?:\?.*)?$/)
    await expect(button(page, 'ログイン')).toBeVisible()
  }
  await login(page, true)
  await expect(page.getByRole('alert')).toContainText('ログインできませんでした')
  await expect(page.getByRole('alert')).toBeFocused()
  await page.goto('/top')
  await expect(page).toHaveURL(/\/login(?:\?.*)?$/)
})

test('未登録のTOP・メニューとモーダル・CSRF・ログアウト', async ({ page, request, viewport }) => {
  // WebKit の cookies() では Lax が None と報告されるため、全エンジンで送信時の属性を検査する。
  const loginForm = await request.get('/login', { maxRedirects: 0 })
  expect(loginForm.status()).toBe(200)
  const sessionHeader = loginForm.headersArray().find(header =>
    header.name.toLowerCase() === 'set-cookie' && header.value.startsWith('JSESSIONID='))
  const attributes = sessionHeader?.value.split(';').slice(1).map(value => value.trim().toLowerCase())
  expect(attributes).toEqual(expect.arrayContaining(['httponly', 'samesite=lax', 'path=/']))
  expect(attributes).not.toContain('secure')
  await login(page)
  const session = (await page.context().cookies()).find(cookie => cookie.name === 'JSESSIONID')
  expect(session && { httpOnly: session.httpOnly, secure: session.secure })
    .toEqual({ httpOnly: true, secure: false })
  const reload = await page.reload()
  expect(reload?.status()).toBe(200)
  expect(reload?.request().redirectedFrom()).toBeNull()
  await expect(page).toHaveURL('/top')
  await expect(page.getByRole('alert')).toContainText('本日の健康情報が未登録です')
  await expect(page.locator('canvas#chart')).toHaveCount(0)
  await expect(page.getByText('健康情報が未登録です。', { exact: true })).toBeVisible()
  await expect(link(page, '健康情報を登録')).toHaveAttribute('href', '/healthinfo/input')
  const footer = page.getByRole('contentinfo')
  await expect(footer.locator('svg.lucide-house')).toHaveAttribute('aria-hidden', 'true')
  await expect(footer.locator('svg.lucide-bell')).toBeVisible()
  await search(page)
  await expect(page.getByText('健康情報の登録がありません', { exact: true })).toBeVisible()
  await expect(page.locator('canvas#chart')).toHaveCount(0)
  await expectLayout(page)
  await page.goto('/login')
  await openMenu(page)
  await button(page, 'BMI').click()
  await expect(page.getByRole('dialog', { name: 'BMIについて' }).getByRole('table')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(button(page, 'BMI')).toBeFocused()
  await page.keyboard.press('Escape')
  await footer.getByRole('link', { name: 'ホーム' }).click()
  await expectLayout(page)
  await expect(page.locator('script[src*=jquery], script[src*=bootstrap]')).toHaveCount(0)
  const trigger = page.locator('button[aria-controls=menu]')
  await trigger.focus()
  await page.keyboard.press('Enter')
  await expect(trigger).toHaveAttribute('aria-expanded', 'true')
  await expect(page.locator('#menu')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(trigger).toHaveAttribute('aria-expanded', 'false')
  await expect(trigger).toBeFocused()
  await page.setViewportSize({ width: 640, height: 320 })
  const menu = await openMenu(page)
  await expect(menu.getByRole('link')).toHaveCount(12)
  await expect(menu.getByRole('link', { name: '食事履歴' })).toHaveAttribute('href', '/meals')
  await expect(menu.getByRole('link', { name: '食品検索' })).toHaveAttribute('href', '/foods')
  await expect(menu.getByRole('link', { name: '運動・筋トレ' })).toHaveAttribute('href', '/workouts')
  for (const name of ['BMI', '標準体重', '基礎代謝量']) {
    const control = menu.getByRole('button', { name, exact: true })
    await control.click()
    const dialog = page.getByRole('dialog', { name: name + 'について' })
    await expect(dialog).toBeVisible()
    await expect(dialog.getByRole('button', { name: '閉じる' })).toBeInViewport()
    await page.keyboard.press('Escape')
    await expect(dialog).toBeHidden()
    await expect(control).toBeFocused()
  }
  await page.setViewportSize(viewport!)
  await expect(menu.getByRole('link', { name: '一括登録' })).toBeVisible()
  await menu.getByRole('link', { name: '健康情報入力' }).click()
  await expect(page).toHaveURL(/\/healthinfo\/input$/)
  await expectLayout(page)
  const rejected = await page.request.post('/logout', { maxRedirects: 0 })
  expect(rejected.status()).toBe(403)
  checkHeaders(rejected.headers())
  await page.goto('/top')
  await logout(page)
  await expect(page.getByRole('alert')).toContainText('ログアウトしました')
  await page.goto('/top')
  await expect(page).toHaveURL(/\/login(?:\?.*)?$/)
})

test('お知らせと計算の説明を画面内で開閉する', async ({ page }) => {
  await login(page)
  await page.goto('/news/list')
  await expectLayout(page)
  const title = page.getByRole('button', { name: /テスト用のお知らせ/ })
  const detail = page.locator('strong').filter({ hasText: '詳細本文' })
  await expect(title).toHaveAttribute('aria-expanded', 'false')
  await title.click()
  await expect(title).toHaveAttribute('aria-expanded', 'true')
  await expect(detail).toBeVisible()
  await expect(title).toContainText('<em>テスト用のお知らせ</em>')
  await expect(title.locator('em')).toHaveCount(0)
  await expect(detail).not.toHaveAttribute('x-data')
  await expect(page.locator('article a[href]')).toHaveCount(1)
  await expect(page.locator('article a[href]')).toHaveAttribute('href', 'https://example.test/info')
  await title.press('Space')
  await expect(detail).toBeHidden()
  await page.goto('/caloriecalc/index')
  await expect(page.getByRole('progressbar')).toHaveJSProperty('max', 4)
  await expectLayout(page)
  const trigger = button(page, '生活活動代謝について')
  await trigger.click()
  const dialog = page.getByRole('dialog', { name: '生活活動代謝について' })
  await expect(dialog).toBeVisible()
  await dialog.getByRole('button', { name: '閉じる' }).click()
  await expect(dialog).toBeHidden()
  await expect(trigger).toBeFocused()
  await page.locator('#height').fill('170')
  await page.locator('#weight').fill('65')
  await page.locator('#lifeWorkMetabolism').fill('500')
  await button(page, '計 算').click()
  await expect(page.getByText('1700', { exact: true })).toBeVisible()
  await expectLayout(page)
  await button(page, '1日のカロリーの計算方法').click()
  await expect(page.getByRole('dialog', { name: '1日のカロリーの計算方法' })).toBeVisible()
  await page.keyboard.press('Escape')
  await page.goto('/breathingcapacity/index')
  await expectLayout(page)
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
  await expectLayout(page)
  await height.fill('170')
  await calculate.click()
  await expect(page.getByText('3000', { exact: true })).toBeVisible()
  await expectLayout(page)
})

test('キーボードでログインし、入力エラーを修正して登録・照会に進む', async ({ page }) => {
  const { email, password } = await createDashboardUser(page)
  const tabTo = async (target: Locator) => {
    await expect(target).toBeVisible()
    for (let i = 0; i < 15; i++) {
      await page.keyboard.press('Tab')
      if (await target.evaluate(element => element === document.activeElement)) return
    }
    await expect(target).toBeFocused()
  }
  await page.goto('/login')
  await tabTo(page.getByLabel('メールアドレス'))
  await page.keyboard.type(email)
  await page.keyboard.press('Tab')
  await page.keyboard.type(password)
  await page.keyboard.press('Enter')
  await tabTo(link(page, '健康情報を登録'))
  await page.keyboard.press('Enter')
  const height = page.getByLabel('身長', { exact: true })
  await tabTo(height)
  await page.keyboard.type('301')
  await page.keyboard.press('Tab')
  await page.keyboard.type('65')
  await page.keyboard.press('Enter')
  await expect(height).toHaveAccessibleDescription(/身長が不正な値です/)
  await expect(height).toBeFocused()
  await page.keyboard.press('ControlOrMeta+a')
  await page.keyboard.type('170')
  await expect(height).toHaveAttribute('aria-invalid', 'false')
  await page.keyboard.press('Enter')
  await tabTo(button(page, '確 定'))
  await page.keyboard.press('Enter')
  await tabTo(link(page, 'トップへ戻る'))
  await page.keyboard.press('Enter')
  await tabTo(link(page, '健康情報を登録'))
  await tabTo(link(page, 'すべて見る'))
  await page.keyboard.press('Enter')
  await tabTo(page.getByLabel('期間で検索'))
  await page.keyboard.press('ArrowRight')
  await expect(page.getByLabel('終了日')).toBeHidden()
  await page.keyboard.press('Tab')
  await expect(page.getByLabel('開始日または指定日')).toBeFocused()
})

test('入力途中の終了日を残して単日検索し、期間指定に戻すと終了日を入力できる', async ({ page }) => {
  await login(page)
  await page.goto('/healthinforeference/index')
  await page.locator('#fromHealthInfoRegDate').fill('2024-02-29')
  const end = page.locator('#toHealthInfoRegDate')
  await end.press('2')
  await page.getByLabel('1日を指定', { exact: true }).check()
  await expect(end).toBeHidden()
  await expect(end).toBeDisabled()
  await button(page, '検 索').click()
  await expect(page).toHaveURL(url => url.pathname === '/healthinforeference/refer'
    && url.searchParams.get('healthInfoRegDateSelectFlag') === '1'
    && url.searchParams.get('fromHealthInfoRegDate') === '2024-02-29'
    && !url.searchParams.has('toHealthInfoRegDate'))
  await expect(page.getByRole('status')).toContainText('健康情報の登録がありません')
  await expect(end).toBeDisabled()
  await page.getByLabel('期間で検索').check()
  await expect(end).toBeEditable()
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
  await expect(height).toBeFocused()
  await expect(height).toHaveAccessibleDescription(/cm.*身長が不正な値です/)
  await expect(progress).toHaveJSProperty('value', 2)
  await expect(height).toHaveValue('301')
  await expect(weight).toHaveValue('64')
  // エラー応答は POST。履歴の再送信に依存せず、通常の入力画面から戻る操作を検証する。
  await page.goto('/healthinfo/input')
  await height.fill('170')
  await weight.fill('64')
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: '64 kg' })).toBeVisible()
  await expectLayout(page)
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
  await expectLayout(page)
  const mobile = viewport!.width < 768
  for (const type of ['csv', 'xlsx'] as const) {
    const control = page.locator(`form[action="/healthinfo/${type === 'csv' ? 'csv' : 'excel'}download"] button[type=submit]`)
    await expect(control.locator('svg.lucide')).toHaveCount(1)
    await expect(control).toBeVisible()
    await download(page, control, type)
  }
  await link(page, 'トップへ戻る').click()
  await expect(page.locator('.ui-metric').getByText('65.0', { exact: true })).toBeVisible()
  await expect(page.getByRole('alert')).toHaveCount(0)
  await expect(page.getByText('本日登録済み')).toBeVisible()
  await expect(page.getByText('-5.0 kg', { exact: true })).toBeVisible()
  await expectChart(page, 1)
  const point = page.locator('#chart-data [data-label]')
  await expect(point).toHaveAttribute('data-weight', '65.000')
  await expect(point).toHaveAttribute('data-bmi', '22.491')
  await expect(point).toHaveAttribute('data-standard-weight', '63.580')
  await expect(page.getByText('初回の記録')).toBeVisible()
  await expect(page.locator('.ui-recent tbody td:last-child')).toHaveText('—')
  await expect(page.locator('#bmi-needle')).toHaveAttribute('transform', /^rotate\(-/)
  await expect(link(page, '目標体重を変更')).toHaveAttribute('href', '/accountsetting/input')
  for (const name of ['BMI', '標準体重']) {
    const trigger = button(page, name + 'の説明')
    await trigger.click()
    await expect(page.getByRole('dialog', { name: name + 'について' })).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(trigger).toBeFocused()
  }
  const legend = button(page, '体重')
  await expect(legend).toHaveAttribute('aria-pressed', 'true')
  await button(page, 'BMI').press('Space')
  await button(page, 'ダークモード').click()
  await expect(page.locator('body')).toHaveCSS('--color-brand', '#62dfc9')
  await expect.poll(() => page.locator('#chart').evaluate((canvas: HTMLCanvasElement) => {
    const pixels = canvas.getContext('2d')!.getImageData(0, 0, canvas.width, canvas.height).data
    const bmi = getComputedStyle(canvas).getPropertyValue('--color-bmi').trim()
    const rgb = Number.parseInt(bmi.slice(1), 16)
    for (let i = 0; i < pixels.length; i += 4) {
      if (pixels[i + 3] === 255 && (pixels[i]! << 16 | pixels[i + 1]! << 8 | pixels[i + 2]!) === rgb) return true
    }
    return false
  })).toBe(true)
  await expect(button(page, 'BMI')).toHaveAttribute('aria-pressed', 'true')
  await expect(page.locator('#chart-unit')).toBeEmpty()
  await button(page, 'ダークモード').click()
  await button(page, '標準体重').click()
  await expect(button(page, '標準体重')).toHaveAttribute('aria-pressed', 'true')
  await expect(button(page, 'BMI')).toHaveAttribute('aria-pressed', 'false')
  await expect(page.locator('#chart-unit')).toHaveText('（kg）')
  await expect(legend).toHaveAttribute('aria-pressed', 'false')
  await legend.press('Enter')
  await expect(legend).toHaveAttribute('aria-pressed', 'true')
  await page.locator('#chart-data summary').press('Enter')
  const table = page.getByRole('table', { name: 'グラフの記録' })
  await expect(table.getByRole('cell')).toHaveText(['65.000', '22.491', '63.580', '未登録', '未登録', '未登録', '未登録', '未登録'])
  await page.locator('#chart-data summary').press('Space')
  await expect(table).toBeHidden()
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
  if (mobile) {
    const chart = page.locator('#chart')
    await expect(chart).not.toBeInViewport()
    expect(await page.evaluate(() => performance.getEntriesByType('resource')
      .some(entry => entry.name.includes('/assets/health-chart-')))).toBe(false)
  }
  await expectChart(page, 1)
  await expectLayout(page)
  await download(page, page.locator('#csv-download'), 'csv')
  await download(page, page.locator('#excel-download'), 'xlsx')
  await link(page, '詳細').click()
  await expect(page.getByRole('heading', { name: /健康情報詳細/ })).toBeVisible()
  await expect(page.getByRole('cell', { name: '65.000' })).toBeVisible()
  await expectLayout(page)
  const detail = page.url()
  await logout(page)
  await login(page)
  await page.goto(detail)
  await expect(page.getByRole('alert')).toContainText('健康情報IDの指定が不正')
  await expect(page.getByRole('cell')).toHaveCount(0)
  await expectLayout(page)
})

test('同じ日に一括登録した直近10件をTOPで確認できる', async ({ page }) => {
  const id = await openBatchRegistration(page)
  const weights = [66, 65.6, 65.2, 65.5, 65, 64.8, 65.2, 64.9, 64.9, 64.5]
  await page.getByLabel('ファイルを選択').setInputFiles({
    name: 'history.csv', mimeType: 'text/csv',
    buffer: Buffer.from(weights.map(value => id + ',170,' + value + ',20,31,80').join('\r\n')),
  })
  await button(page, 'アップロード').click()
  await expect(page.getByText('登録件数 10')).toBeVisible()
  await button(page, '確 定').click()
  await expect(page.getByRole('heading', { name: '健康情報一括登録完了' })).toBeVisible()
  await page.goto('/top')
  await expectChart(page, 10)
  const latest = page.locator('#chart-data [data-weight]').last()
  await expect(latest).toHaveAttribute('data-body-fat-percentage', '20.000')
  await expect(latest).toHaveAttribute('data-muscle-mass', '31.000')
  await expect(latest).toHaveAttribute('data-waist-circumference', '80.000')
  await expect(latest).toHaveAttribute('data-body-fat-mass', '12.900')
  await expect(latest).toHaveAttribute('data-lean-body-mass', '51.600')
  if (test.info().project.name === 'chromium-desktop') {
    const viewport = page.viewportSize()!
    for (const width of [320, 375, 390, 430, 768, 1024, 1280, 1440, 1920]) {
      await page.setViewportSize({ width, height: viewport.height })
      // 軸だけがリサイズされた状態を見逃さないよう、右端まで体重の線が届くことを確認する。
      await expect.poll(() => page.locator('#chart').evaluate((canvas: HTMLCanvasElement) => {
        if (document.documentElement.scrollWidth > window.innerWidth) return false
        if (!canvas.width || Math.abs(canvas.width - canvas.parentElement!.clientWidth) > 1) return false
        const x = Math.floor(canvas.width * 0.85)
        const pixels = canvas.getContext('2d')!.getImageData(x, 0, canvas.width - x, canvas.height).data
        for (let i = 0; i < pixels.length; i += 4) {
          if (pixels[i]! < 30 && pixels[i + 1]! > 90 && pixels[i + 3]! > 220) return true
        }
        return false
      }), { message: `体重グラフの右端 ${width}px` }).toBe(true)
      if (process.env.DASHBOARD_TOP_SCREENSHOTS === 'true') {
        await page.screenshot({ path: `target/top/${width}.png`, fullPage: true })
        await button(page, 'ダークモード').click()
        await page.screenshot({ path: `target/top/${width}-dark.png`, fullPage: true, animations: 'disabled' })
        await button(page, 'ダークモード').click()
      }
    }
    await page.setViewportSize(viewport)
  }
  await expectLayout(page)
  const rows = page.locator('.ui-recent tbody tr')
  await expect(rows).toHaveCount(5)
  await expect(rows.locator('b')).toHaveText(['64.5', '64.9', '64.9', '65.2', '64.8'])
  await expect(rows.locator('.ui-change span:not([data-lucide])')).toHaveText(['-0.4', '0.0', '-0.3', '+0.4', '-0.2'])
  await expect(page.locator('#weight-trend path[stroke]')).toHaveAttribute('d', /^M.*C/)
  await expect(link(page, 'すべて見る')).toHaveAttribute('href', '/healthinforeference/index')
  await expect(page.locator('header [aria-current=page]')).toHaveText('ホーム')
  await expect(page.locator('#chart-data [data-weight]').last()).toHaveAttribute('data-weight', '64.500')
  await button(page, '腹囲').click()
  await expect(page.locator('#chart-unit')).toHaveText('（cm）')
  await button(page, '体脂肪率').click()
  await expect(page.locator('#chart-unit')).toHaveText('（%）')
  await button(page, '標準体重').click()
  await expectChart(page, 10)
  await expect(button(page, '標準体重')).toHaveAttribute('aria-pressed', 'true')

  const analysis = page.locator('#analysis')
  await expect(analysis.getByText('1日', { exact: true })).toBeVisible()
  await expect(analysis.locator('#daily-data [data-weight]')).toHaveCount(1)
  await expect(analysis.locator('#daily-data [data-weight]')).toHaveAttribute('data-weight', '64.500')
  await analysis.getByRole('link', { name: '7日間' }).click()
  await expect(analysis.getByText('（登録率 14.3%）')).toBeVisible()
  const metric = analysis.getByLabel('分析グラフの指標')
  await metric.scrollIntoViewIfNeeded()
  await expect(metric).toBeEnabled()
  await button(page, '期間分析の7日移動平均を表示').press('Space')
  await button(page, 'ダークモード').click()
  await expect(button(page, '期間分析の7日移動平均を表示')).toHaveAttribute('aria-pressed', 'false')
  await metric.selectOption('bmi')
  await expect(analysis.getByRole('img', { name: 'BMIの推移' })).toBeVisible()
  await metric.selectOption('difference')
  await expect(analysis.getByRole('img', { name: '目標との差の推移' })).toBeVisible()
  await metric.selectOption('weight')
  await expect(button(page, '期間分析の目標体重を表示')).toHaveAttribute('aria-pressed', 'true')
  await analysis.locator('summary').press('Enter')
  await expect(analysis.locator('tbody [data-week]')).toHaveAttribute('data-week', '64.500')
  await expectFits(page)
  await analysis.getByLabel('開始日').fill('2024-02-29')
  await analysis.getByLabel('終了日').fill('2024-02-29')
  await button(page, '指定期間で表示').click()
  await expect(analysis.getByText(/この期間に記録はありません/)).toBeVisible()
  await expect(analysis.locator('canvas')).toHaveCount(0)
  await analysis.getByLabel('終了日').fill('2024-02-28')
  await button(page, '指定期間で表示').click()
  await expect(analysis.getByRole('alert')).toContainText('366日以内')
  await expectFits(page)
})

async function openBatchRegistration(page: Page) {
  await login(page)
  const menu = await openMenu(page)
  const user = await menu.getByText(/ユーザID\s*:/).textContent()
  const id = user!.match(/\d+/)![0]
  await menu.getByRole('link', { name: '一括登録' }).click()
  await expectLayout(page)
  return id
}

async function uploadBatch(page: Page, firstId: string, secondId: string) {
  // POST 後のエラー表示は、入力時にエラーを解消する module の実行より先に現れる。
  await page.waitForLoadState('domcontentloaded')
  await page.getByLabel('ファイルを選択').setInputFiles({
    name: 'batch.csv', mimeType: 'text/csv',
    buffer: Buffer.from(`${firstId},170,64\r\n${secondId},170,65`),
  })
  await expect(page.locator('#multipartFile-error')).toBeHidden()
  await button(page, 'アップロード').click()
}

test('CSVの2行目が別ユーザーなら確認に進まず、本人の1行目も登録しない', async ({ page }) => {
  const otherId = await openBatchRegistration(page)
  await logout(page)
  await expect(page.getByRole('alert')).toContainText('ログアウトしました')
  const id = await openBatchRegistration(page)
  expect(id).not.toBe(otherId)
  await uploadBatch(page, id, otherId)
  await expect(page.getByRole('heading', { name: '健康情報一括登録', exact: true })).toBeVisible()
  await expect(page.locator('#multipartFile-error')).toHaveText('2行目のユーザIDが不正です。')
  await expect(page.locator('#multipartFile-error')).toBeVisible()
  await expect(button(page, 'アップロード')).toBeEnabled()
  await expect(button(page, '確 定')).toHaveCount(0)
  await expectLayout(page)
  await page.goto('/top')
  await expect(page.getByText('健康情報が未登録です。', { exact: true })).toBeVisible()
  await search(page)
  await expect(page.getByRole('status')).toContainText('健康情報の登録がありません')
  await expect(link(page, '詳細')).toHaveCount(0)
})

test('本人のCSVを一括登録し、IDで絞り込んだ結果を照会・出力', async ({ page }) => {
  const id = await openBatchRegistration(page)
  await expect(page.locator('script[src*=jquery]')).toHaveCount(0)
  await button(page, 'アップロード').click()
  await expect(page.locator('#multipartFile-error')).toContainText('ファイルを選択してください')
  await expect(button(page, 'アップロード')).toBeEnabled()
  await uploadBatch(page, '0', id)
  await expect(page.locator('#multipartFile-error')).toHaveText('1行目のユーザIDが不正です。')
  await uploadBatch(page, id, id)
  await expect(page.getByText('登録件数 2')).toBeVisible()
  await expectLayout(page)
  await button(page, '確 定').click()
  await expect(page.getByRole('heading', { name: '健康情報一括登録完了' })).toBeVisible()
  await expectLayout(page)
  await search(page)
  await expect(link(page, '詳細')).toHaveCount(2)
  await expectChart(page, 2)
  const chart = page.locator('#chart')
  const snapshot = () => chart.evaluate((canvas: HTMLCanvasElement) => {
    const pixels = canvas.getContext('2d')!.getImageData(0, 0, canvas.width, canvas.height)
    return pixels.data.reduce((total, value) => total + value, 0)
  })
  await chart.scrollIntoViewIfNeeded()
  const before = await snapshot()
  if (test.info().project.use.hasTouch) await chart.tap()
  else await chart.hover()
  await expect.poll(snapshot).not.toBe(before)
  for (const value of ['64.000', '65.000']) {
    await expect(page.getByRole('cell', { name: value })).toBeVisible()
  }

  // 登録日を含まない期間を指定し、IDが優先されることを確認する。
  const row = page.getByRole('row').filter({ has: page.getByRole('cell', { name: '65.000', exact: true }) })
  const detail = row.getByRole('link', { name: '詳細' })
  const href = await detail.getAttribute('href')
  const recordId = new URL(href!, page.url()).searchParams.get('seqHealthInfoId')
  await page.getByLabel('健康情報ID（任意）').fill(recordId!)
  await page.locator('#toHealthInfoRegDate').fill('2000-01-01')
  await button(page, '検 索').click()
  await expect(link(page, '詳細')).toHaveCount(1)
  await expect(detail).toHaveAttribute('href', href!)
  await expectChart(page, 1)
  await expect(page.locator('#chart-data [data-weight]')).toHaveAttribute('data-weight', '65.000')
  await download(page, link(page, 'CSVダウンロード'), 'csv')
})

test('体組成の単票登録と目標変更後に前回差と増減両方向の達成状況を確認する', async ({ page }) => {
  const { email, password } = await login(page)
  async function measure(fat: string, muscle: string, waist: string) {
    await page.goto('/healthinfo/input')
    await page.locator('#height').fill('170')
    await page.locator('#weight').fill('65')
    await page.locator('#bodyFatPercentage').fill(fat)
    await page.locator('#muscleMass').fill(muscle)
    await page.locator('#waistCircumference').fill(waist)
    await button(page, '確 認').click()
    await button(page, '確 定').click()
    await link(page, 'トップへ戻る').click()
  }
  await measure('21', '30', '82')
  await link(page, '目標を設定').click()
  await page.locator('#currentPassword').fill(password)
  const changed = password.slice(0, 16) + 'Next1'
  await page.locator('#password').fill(changed)
  await page.locator('#goalBodyFatPercentage').fill('20')
  await page.locator('#goalMuscleMass').fill('32')
  await page.locator('#goalWaistCircumference').fill('78')
  await button(page, '確 認').click()
  await button(page, '確 定').click()
  await expect(page).toHaveURL(/\/login\?updated=true$/)
  await signIn(page, email, changed)
  const rows = page.getByRole('region', { name: '体組成の最新値と目標' }).locator('tbody tr')
  await expect(rows.nth(0).locator('td').last()).toHaveText('未達成')
  await measure('19', '33', '80')
  await expect(rows.nth(0).locator('td')).toHaveText(['19.000', '-2.000', '20.000', '1.000', '達成'])
  await expect(rows.nth(1).locator('td')).toHaveText(['33.000', '3.000', '32.000', '-1.000', '達成'])
  await expect(rows.nth(2).locator('td')).toHaveText(['80.000', '-2.000', '78.000', '-2.000', '未達成'])
  await expect(rows.nth(3).locator('td').first()).toHaveText('12.350')
  await expect(rows.nth(4).locator('td').first()).toHaveText('52.650')
})

test('設定変更と問い合わせのエラー修正・確認・完了', async ({ page, browser, baseURL }) => {
  const { email, password } = await login(page)
  const other = await browser.newPage({ baseURL })
  await signIn(other, email, password)
  await page.goto('/accountsetting/input')
  await expect(page.locator('#birthDate')).toHaveAttribute('type', 'date')
  await expect(page.locator('#birthDate')).toHaveValue('1990-01-01')
  await expectLayout(page)
  await page.locator('#currentPassword').fill(password)
  const changed = password.slice(0, 16) + '🍁'.repeat(56)
  await page.locator('#password').fill(changed)
  await page.locator('#goalWeight').fill('61')
  await button(page, '確 認').click()
  await expect(page.getByRole('heading', { name: 'ユーザ設定変更確認' })).toBeVisible()
  await expect(page.getByRole('cell', { name: /@example\.test$/ })).toBeVisible()
  await expectLayout(page)
  await button(page, '確 定').click()
  await expect(page).toHaveURL(/\/login\?updated=true$/)
  await expect(page.getByRole('alert')).toContainText('ユーザの更新が正常に完了しました')
  await other.goto('/top')
  await expect(other).toHaveURL(/\/login$/)
  await other.close()
  await signIn(page, email, changed)
  await expectLayout(page)
  await page.goto('/inquiry/input')
  await expectLayout(page)
  await page.getByLabel('問い合わせ件名').fill('a'.repeat(26))
  await page.getByLabel('問い合わせカテゴリー').selectOption({ label: '操作方法' })
  await page.getByLabel('問い合わせ内容').fill('b'.repeat(251))
  await button(page, '確 認').click()
  await expect(page.locator('#title-error')).toContainText('25文字以内')
  await expect(page.locator('#body-error')).toContainText('250文字以内')
  await expectLayout(page)
  await expect(page.locator('#type')).toHaveValue('1')
  const subject = '<b>操作の質問</b> & "確認"'
  const body = '<em>詳細</em> & 説明'.padEnd(250, 'b')
  await page.locator('#title').fill(subject)
  await page.getByLabel('問い合わせ内容').fill(body)
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: subject })).toBeVisible()
  await expect(page.getByRole('cell', { name: body })).toBeVisible()
  await expect(page.locator('td b, td em')).toHaveCount(0)
  await expect(page.getByRole('cell', { name: '操作方法' })).toBeVisible()
  await expectLayout(page)
  await button(page, '確 定').click()
  await expect(page.getByRole('alert')).toContainText('お問い合わせを受け付けました')
  await expectLayout(page)
})

test('回復の再申請・受付・パスワード不一致・確認・完了', async ({ page, request }) => {
  const denied = await page.goto('/accountrecovery/edit/12')
  expect(denied?.status()).toBe(403)
  await expect(page.getByRole('alert')).toContainText('再設定を続けられません')
  await expectLayout(page)
  await link(page, 'パスワード再設定を申し込む').click()
  await page.getByLabel('メールアドレス').fill('recovery@example.test')
  await button(page, 'メール送信').click()
  await expect(page.getByRole('heading', { name: 'パスワード再設定の受付' })).toBeVisible()
  await expectLayout(page)

  const recoveryLink = '/accountrecovery/edit/12?token=example-link'
  // ブラウザーとセッションを共有しないテスト用クライアントで、回復リンクの応答自体を確認する。
  const redirect = await request.get(recoveryLink, { maxRedirects: 0 })
  expect(redirect.status()).toBe(303)
  checkHeaders(redirect.headers())
  await page.goto(recoveryLink)
  await expect(page).toHaveURL('/accountrecovery/edit/12')
  await expectLayout(page)
  const password = randomBytes(8).toString('hex')
  await page.locator('#password').fill(password)
  await page.locator('#confirmPassword').fill('different-input-01')
  await button(page, '確 認').click()
  await expect(page.getByRole('alert')).toContainText('一致しません')
  await expect(page.locator('#password')).toHaveValue('')
  await expectLayout(page)
  await page.locator('#password').fill(password)
  await page.locator('#confirmPassword').fill(password)
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: 'recovery@example.test' })).toBeVisible()
  await expectLayout(page)
  await button(page, '確 定').click()
  await expect(page).toHaveURL('/login')
  await expect(page.getByRole('alert')).toContainText('パスワードが更新されました')
  await expectLayout(page)
})

test('健康情報APIキーを本人が発行し、再表示せずに失効できる', async ({ page }) => {
  const { password } = await login(page)
  await page.goto('/accountsetting/input')
  await link(page, '健康情報APIキーの管理').click()
  await expect(page.locator('main code')).toHaveCount(0)
  await page.getByLabel('現在のパスワード').fill(password)
  await page.getByLabel('発行・再発行する').check()
  await button(page, '選択した操作を実行').click()
  await expect(page.locator('main code')).toBeVisible()
  await expectLayout(page)
  await link(page, 'キーの管理に戻る').click()
  await expect(page.locator('main code')).toHaveCount(0)
  await page.getByLabel('現在のパスワード').fill(password)
  await page.getByLabel('失効させる').check()
  await button(page, '選択した操作を実行').click()
  await expect(page.getByText('APIキーを失効させました。')).toBeVisible()
  await expect(page.locator('main code')).toHaveCount(0)
})

import { randomBytes } from 'node:crypto'
import { expect, test, type Locator, type Page } from '@playwright/test'

test.beforeEach(async ({ context, baseURL }) => {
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
  await page.getByLabel('目標体重').fill('60')
  await button(page, '確 認').click()
  await button(page, '確 定').click()
  await expect(page.getByRole('alert')).toContainText('アカウント作成が完了しました')
  return { email, password }
}

async function login(page: Page, fail = false) {
  const { email, password } = await createAccount(page)
  await page.goto('/login')
  await page.getByPlaceholder('メールアドレス').fill(email)
  await page.getByPlaceholder('パスワード').fill(fail ? 'wrong' : password)
  await button(page, 'ログイン').click()
  if (!fail) {
    await expect(page).toHaveURL(/\/top$/)
    await expect(page.getByRole('heading', { name: '最新の健康情報' })).toBeVisible()
  }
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
  await page.locator('#fromHealthInfoRegDate').fill('2000-01-01')
  await page.locator('#toHealthInfoRegDate').fill('2099-12-31')
  await button(page, '検 索').click()
}

async function expectChart(page: Page, count: number) {
  const chart = page.locator('canvas#chart')
  await expect(chart).toBeVisible()
  await expect(chart.locator('[data-weight]')).toHaveCount(count)
  await expect.poll(() => chart.evaluate((canvas: HTMLCanvasElement) => {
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
  await expect(page.locator('canvas [data-weight]')).toHaveCount(0)
  await expectFits(page)
  await openMenu(page, 'その他')
  await link(page, 'BMI').click()
  const dialog = page.getByRole('dialog')
  await expect(dialog.getByRole('heading', { name: 'BMIについて' })).toBeVisible()
  // 表示アニメーションの途中は Bootstrap が閉じる操作を受け付けない。
  await expect(dialog).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(dialog).toBeHidden()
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

test('入力エラー・確認から戻る・登録・グラフ・照会と本人限定の詳細・出力', async ({ page, viewport }) => {
  await login(page)
  await page.getByRole('alert').getByRole('link').click()
  const height = page.getByLabel('身長', { exact: true })
  const weight = page.getByLabel('体重', { exact: true })
  await height.fill('301')
  await weight.fill('64')
  await button(page, '確 認').click()
  await expect(page.getByText('身長が不正な値です')).toBeVisible()
  await expect(height).toHaveValue('301')
  await expect(weight).toHaveValue('64')
  // エラー応答は POST。履歴の再送信に依存せず、通常の入力画面から戻る操作を検証する。
  await page.goto('/healthinfo/input')
  await height.fill('170')
  await weight.fill('64')
  await button(page, '確 認').click()
  await expect(page.getByRole('cell', { name: '64 kg' })).toBeVisible()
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
    const control = page.locator(`form[action="/healthinfo/${type === 'csv' ? 'csv' : 'excel'}download"] input[type=image]`)
    if (mobile) await expect(control).toBeHidden()
    else await download(page, control, type)
  }
  await link(page, 'トップへ戻る').click()
  await expect(page.getByText('65.000', { exact: true })).toBeVisible()
  await expect(page.getByRole('alert')).toHaveCount(0)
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
  await page.getByLabel('ファイルを選択').setInputFiles({
    name: 'batch.csv', mimeType: 'text/csv',
    buffer: Buffer.from(`${id},170,64\r\n${id},170,65`),
  })
  await button(page, 'アップロード').click()
  await expect(page.getByText('登録件数 2')).toBeVisible()
  await button(page, '確 定').click()
  await expect(page.getByRole('heading', { name: '健康情報一括登録完了' })).toBeVisible()
  await search(page)
  await expect(link(page, '詳細')).toHaveCount(2)
  for (const value of ['64.000', '65.000']) {
    await expect(page.getByRole('cell', { name: value })).toBeVisible()
  }
})

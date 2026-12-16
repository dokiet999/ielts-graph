import { expect, test, type Page } from '@playwright/test'

async function login(page: Page) {
  await page.goto('/login')
  await page.getByLabel('Tên đăng nhập').fill('student_enrolled')
  await page.getByLabel('Mật khẩu').fill('Demo@123')
  await page.getByRole('button', { name: 'Đăng nhập' }).click()
  await expect(page.getByRole('heading', { name: /Xin chào/ })).toBeVisible()
}

/** Value of the "Số câu đúng" metric on the result page. */
const correctCount = (page: Page) =>
  page.getByText('Số câu đúng').locator('xpath=following-sibling::p[1]')

test.beforeEach(async ({ page }) => {
  // Start every test from fresh mock data and an empty session.
  await page.goto('/login')
  await page.evaluate(() => localStorage.clear())
})

test('redirects guests to the login page', async ({ page }) => {
  await page.goto('/courses')
  await expect(page).toHaveURL(/\/login$/)
})

test('reading practice: course → exercise → submit → result → review', async ({ page }) => {
  await login(page)

  await page.getByRole('link', { name: 'Khóa học', exact: true }).click()
  await page.getByRole('link', { name: /IELTS Foundation 5.0/ }).click()
  // Pick the Reading stage explicitly: "Vào học" opens the first unfinished stage.
  await page.getByRole('link', { name: /Reading nền tảng/ }).click()
  await expect(page.getByRole('heading', { name: 'Overview' })).toBeVisible()

  await page.getByRole('link', { name: 'Bài luyện', exact: true }).click()
  // The exercise was done before (mock data): its card opens the attempt history, "Làm lại" starts it again.
  await page.getByRole('button', { name: /Farming in the Sky/ }).click()
  await page.getByRole('dialog').getByRole('link', { name: /Làm lại/ }).click()

  // Question 1 (true/false) and question 6 (fill in the blank).
  await expect(page.getByText('Farming in the Sky').first()).toBeVisible()
  await page
    .getByRole('radiogroup', { name: 'Câu 1' })
    .getByRole('radio', { name: /^A\s*TRUE$/ })
    .click()
  await page.getByRole('button', { name: /^Câu 6/ }).click()
  await page.getByRole('textbox', { name: 'Câu 6' }).fill('sponge')
  await expect(page.getByText('Đã làm 2 / 13')).toBeVisible()

  // Answers survive a reload.
  await page.reload()
  await expect(page.getByText('Đã làm 2 / 13')).toBeVisible()

  // The submit button is on the last group.
  await page.getByRole('button', { name: /^Câu 13/ }).click()
  await page.getByRole('button', { name: 'Nộp bài' }).click()
  await expect(page.getByRole('dialog', { name: 'Nộp bài?' })).toContainText(
    'Còn 11 câu chưa trả lời',
  )
  await page.getByRole('dialog').getByRole('button', { name: 'Nộp bài' }).click()

  await expect(page).toHaveURL(/\/submissions\/sub-/)
  await expect(correctCount(page)).toHaveText('2/13')
  // Practice is never converted to a band (backend rule).
  await expect(page.getByText(/band/i)).toHaveCount(0)

  await page.getByRole('link', { name: /Xem lại chi tiết/ }).click()
  await expect(page.getByText(/Câu 1: Đúng/)).toBeVisible()
})

test('listening practice shows audio controls and hides the transcript until review', async ({
  page,
}) => {
  await login(page)
  await page.goto('/run/ex-listening-01')
  await expect(page.getByRole('heading', { name: 'Section 1' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Phát' })).toBeVisible()
  await expect(page.getByText('Transcript', { exact: true })).toHaveCount(0)

  await page.getByRole('textbox', { name: 'Câu 1' }).fill('Thornley')
  await page.getByRole('textbox', { name: 'Câu 2' }).fill('493 826')
  await page.getByRole('button', { name: /^Câu 10/ }).click()
  await page.getByRole('button', { name: 'Nộp bài' }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Nộp bài' }).click()
  await expect(correctCount(page)).toHaveText('2/10')

  await page.getByRole('link', { name: /Xem lại chi tiết/ }).click()
  await expect(page.getByText('Transcript', { exact: true })).toBeVisible()
})

test('quiz checks each answer and keeps progress after a reload', async ({ page }) => {
  await login(page)
  await page.goto('/run/ex-st-quiz-reading-01')
  await expect(page.getByText(/^Câu 1\/13/)).toBeVisible()

  // Question 1 is TRUE (correct); question 2 is FALSE, so answering TRUE is wrong.
  await page.getByRole('radio', { name: /^A\s*TRUE$/ }).click()
  await page.getByRole('button', { name: 'Kiểm tra' }).click()
  await expect(page.getByText('Chính xác!')).toBeVisible()
  await page.getByRole('button', { name: 'Tiếp tục' }).click()

  await page.getByRole('radio', { name: /^A\s*TRUE$/ }).click()
  await page.getByRole('button', { name: 'Kiểm tra' }).click()
  await expect(page.getByText('Chưa chính xác')).toBeVisible()
  await expect(page.getByText(/Đáp án đúng:/)).toContainText('FALSE')
  await page.getByRole('button', { name: 'Tiếp tục' }).click()

  await page.reload()
  await expect(page.getByText(/^Câu 3\/13/)).toBeVisible()
})

test('login sends a Bearer token and never stores the password', async ({ page }) => {
  const authHeaders: string[] = []
  page.on('request', (req) => {
    if (req.url().includes('/api/')) authHeaders.push(req.headers()['authorization'] ?? '')
  })
  await login(page)

  const sent = authHeaders.filter(Boolean)
  expect(sent.length).toBeGreaterThan(0)
  expect(sent.every((h) => h.startsWith('Bearer '))).toBe(true)
  const stored = await page.evaluate(() => JSON.stringify(localStorage))
  expect(stored).not.toContain('Demo@123')
  expect(stored).not.toContain('Basic ')
})

test('wrong password shows an error and stays on the login page', async ({ page }) => {
  await page.goto('/login')
  await page.getByLabel('Tên đăng nhập').fill('student_enrolled')
  await page.getByLabel('Mật khẩu').fill('Wrong@123')
  await page.getByRole('button', { name: 'Đăng nhập' }).click()
  await expect(page.getByRole('alert')).toHaveText('Tên đăng nhập hoặc mật khẩu không đúng.')
  await expect(page).toHaveURL(/\/login$/)
})

test('register a learner, then log out and back in', async ({ page }) => {
  await page.goto('/register')
  await page.getByLabel('Họ và tên').fill('Nguyễn Văn An')
  await page.getByLabel('Tên đăng nhập').fill('Nguyen_An')
  await page.getByLabel('Mật khẩu', { exact: true }).fill('Passw0rd!')
  await page.getByLabel('Nhập lại mật khẩu').fill('Passw0rd!')
  // Email is required
  await page.getByRole('button', { name: 'Đăng ký' }).click()
  await expect(page.getByText('Vui lòng nhập email')).toBeVisible()
  await page.getByLabel('Email').fill('nguyen.an@example.com')
  await page.getByRole('button', { name: 'Đăng ký' }).click()
  await expect(page.getByRole('heading', { name: /Xin chào/ })).toBeVisible()

  await page.getByRole('button', { name: 'Tài khoản' }).click()
  await expect(page.getByText('nguyen.an@example.com')).toBeVisible()
  await page.getByRole('menuitem', { name: 'Đăng xuất' }).click()
  await expect(page).toHaveURL(/\/login$/)

  await page.getByLabel('Tên đăng nhập').fill('nguyen_an')
  await page.getByLabel('Mật khẩu').fill('Passw0rd!')
  await page.getByRole('button', { name: 'Đăng nhập' }).click()
  await expect(page.getByRole('heading', { name: /Xin chào/ })).toBeVisible()
})

test('a registered teacher waits for admin approval', async ({ page }) => {
  await page.goto('/register')
  await page.getByText('Giảng viên', { exact: true }).click()
  await page.getByLabel('Họ và tên').fill('Trần Thu Hà')
  await page.getByLabel('Tên đăng nhập').fill('tran_ha')
  await page.getByLabel('Email').fill('tran.ha@example.com')
  await page.getByLabel('Mật khẩu', { exact: true }).fill('Passw0rd!')
  await page.getByLabel('Nhập lại mật khẩu').fill('Passw0rd!')
  await page.getByRole('button', { name: 'Đăng ký' }).click()
  await expect(page.getByText('@tran_ha')).toBeVisible()

  await page.getByRole('button', { name: 'Về trang đăng nhập' }).click()
  await page.getByLabel('Tên đăng nhập').fill('tran_ha')
  await page.getByLabel('Mật khẩu').fill('Passw0rd!')
  await page.getByRole('button', { name: 'Đăng nhập' }).click()
  await expect(page.getByRole('alert')).toHaveText(
    'Tài khoản giảng viên đang chờ quản trị viên phê duyệt.',
  )
})

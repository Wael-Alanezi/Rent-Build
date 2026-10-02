import { expect } from '@playwright/test'

export const PASSWORD = 'Password123!'
export const API = process.env.API_URL || '/api'

export function isoDate(daysFromToday) {
  const date = new Date()
  date.setDate(date.getDate() + daysFromToday)
  return date.toISOString().slice(0, 10)
}

export async function login(browser, email) {
  const context = await browser.newContext()
  const page = await context.newPage()
  await page.goto('/login')
  await page.getByLabel('Email', { exact: true }).fill(email)
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page.locator('.role-chip')).toBeVisible()
  return page
}

export async function apiToken(request, email) {
  const response = await request.post(`${API}/auth/login`, { data: { email, password: PASSWORD } })
  expect(response.ok()).toBeTruthy()
  return (await response.json()).token
}

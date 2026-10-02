import { expect, test } from '@playwright/test'
import { isoDate, PASSWORD } from './helpers.js'

const DIR = process.env.SCREENSHOT_DIR || '../docs/screenshots'

test.skip(!process.env.SCREENSHOTS, 'Set SCREENSHOTS=1 to refresh the README screenshots')

async function loginAs(page, email) {
  await page.goto('/')
  await page.evaluate(() => localStorage.clear())
  await page.goto('/login')
  await page.getByLabel('Email', { exact: true }).fill(email)
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page.locator('.nav-user .role-chip')).toBeAttached()
}

async function shot(page, name, fullPage = false) {
  await page.waitForLoadState('networkidle')
  await page.evaluate(() => document.fonts.ready)
  await page.screenshot({ path: `${DIR}/${name}.png`, fullPage })
}

test.describe('desktop', () => {
  test.use({ viewport: { width: 1280, height: 800 } })

  test('public pages', async ({ page }) => {
    await page.goto('/')
    await expect(page.locator('.vehicle-card').first()).toBeVisible()
    await shot(page, 'home')
    await page.goto('/vehicles?type=EXCAVATOR')
    await expect(page.locator('.vehicle-card').first()).toBeVisible()
    await page.goto('/vehicles?sort=PRICE_ASC')
    await expect(page.locator('.vehicle-card').first()).toBeVisible()
    const checks = page.locator('.compare-check')
    for (const i of [2, 5, 8]) await checks.nth(i).click()
    await shot(page, 'search')
    await page.getByRole('link', { name: 'Compare now' }).click()
    await expect(page.locator('.compare-table')).toBeVisible()
    await shot(page, 'compare')
  })

  test('renter pages', async ({ page }) => {
    await loginAs(page, 'renter3@rentbuild.sa')
    await page.goto(`/vehicles/1?startDate=${isoDate(21)}&endDate=${isoDate(24)}`)
    await expect(page.locator('.quote')).toBeVisible()
    await shot(page, 'details')
    await loginAs(page, 'renter1@rentbuild.sa')
    await page.goto('/bookings')
    await expect(page.locator('.booking-row').first()).toBeVisible()
    await shot(page, 'my-bookings')
    await page.locator('.booking-row', { hasText: 'Awaiting payment' }).first().getByRole('link', { name: 'Pay now' }).click()
    await expect(page.getByText('Demo payment')).toBeVisible()
    await shot(page, 'payment')
  })

  test('owner pages', async ({ page }) => {
    await loginAs(page, 'owner1@rentbuild.sa')
    await page.goto('/owner')
    await expect(page.locator('.listing-row').first()).toBeVisible()
    await shot(page, 'owner-dashboard')
    await page.goto('/owner/bookings')
    await expect(page.locator('.booking-row').first()).toBeVisible()
    await shot(page, 'owner-requests')
    await page.goto('/messages')
    await page.locator('.inbox-item').first().click()
    await expect(page.locator('.bubble').first()).toBeVisible()
    await shot(page, 'messages')
  })

  test('admin pages', async ({ page }) => {
    await loginAs(page, 'admin@rentbuild.sa')
    await page.getByRole('tab', { name: 'Audit log' }).click()
    await expect(page.locator('.audit-action').first()).toBeVisible()
    await shot(page, 'admin-audit')
  })
})

test.describe('tablet', () => {
  test.use({ viewport: { width: 768, height: 1024 } })

  test('tablet layouts', async ({ page }) => {
    await page.goto('/vehicles')
    await expect(page.locator('.vehicle-card').first()).toBeVisible()
    await shot(page, 'tablet-search')
    await loginAs(page, 'renter3@rentbuild.sa')
    await page.goto(`/vehicles/2?startDate=${isoDate(30)}&endDate=${isoDate(33)}`)
    await expect(page.locator('.quote')).toBeVisible()
    await shot(page, 'tablet-details', true)
    await loginAs(page, 'owner1@rentbuild.sa')
    await page.goto('/owner/bookings')
    await expect(page.locator('.booking-row').first()).toBeVisible()
    await shot(page, 'tablet-owner-requests')
  })
})

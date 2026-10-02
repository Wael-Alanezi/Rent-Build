import { expect, test } from '@playwright/test'
import { API, apiToken, isoDate, login } from './helpers.js'

test('owner lists, renter books and messages, owner approves, renter pays, overlap is rejected, admin audits', async ({
  browser,
  request,
}) => {
  const runId = Date.now().toString().slice(-6)
  const model = `E2E Crane ${runId}`
  const price = String(5000 + (Number(runId) % 4000))
  const start = isoDate(60)
  const end = isoDate(62)

  const owner = await login(browser, 'owner2@rentbuild.sa')
  await owner.goto('/owner/vehicles/new')
  await owner.getByLabel('Type', { exact: true }).selectOption('MOBILE_CRANE')
  await owner.getByLabel('Make and model').fill(model)
  await owner.getByLabel('Manufacture year').fill('2022')
  await owner.getByLabel('Capacity (optional)').fill('80 t')
  await owner.getByLabel('Description', { exact: true }).fill('All-terrain crane listed by the end-to-end test suite.')
  await owner.getByLabel('City', { exact: true }).selectOption('JEDDAH')
  await owner.getByLabel('Area / district').fill('Al Rawdah')
  await owner.getByLabel('Price per day (SAR)').fill(price)
  await owner.getByLabel('Minimum rental (days)').fill('1')
  await owner.locator('.photo-add input').setInputFiles('fixtures/vehicle.jpg')
  await expect(owner.locator('.photo-tile')).toHaveCount(1)
  await owner.getByRole('button', { name: 'Publish listing' }).click()
  await expect(owner).toHaveURL(/\/owner$/)
  await expect(owner.locator('.listing-row', { hasText: model })).toBeVisible()

  const renter = await login(browser, 'renter1@rentbuild.sa')
  await renter.goto(`/vehicles?type=MOBILE_CRANE&city=JEDDAH&minPrice=${price}&maxPrice=${price}`)
  await expect(renter.locator('.results-count')).toHaveText('1 vehicle found')
  await renter.getByRole('link', { name: model }).first().click()
  await renter.getByLabel('Start date', { exact: true }).fill(start)
  await renter.getByLabel('End date', { exact: true }).fill(end)
  await expect(renter.locator('.quote')).toContainText('3 days')
  await expect(renter.locator('.quote')).toContainText('Available for your dates')
  await renter.getByRole('button', { name: 'Request booking' }).click()
  await expect(renter.locator('.alert-success')).toContainText('Request sent')

  await renter.getByRole('button', { name: /^Message / }).click()
  await expect(renter).toHaveURL(/\/messages\/\d+/)
  await renter.getByLabel('Message', { exact: true }).fill('Hello, can the crane reach a 30 m lift height?')
  await renter.getByRole('button', { name: 'Send' }).click()
  await expect(renter.locator('.bubble.mine')).toContainText('30 m lift height')

  await owner.goto('/messages')
  await owner.locator('.inbox-item', { hasText: model }).click()
  await expect(owner.locator('.bubble')).toContainText('30 m lift height')
  await owner.getByLabel('Message', { exact: true }).fill('Yes, with the 50 m boom it can.')
  await owner.getByRole('button', { name: 'Send' }).click()
  await expect(renter.locator('.bubble:not(.mine)')).toContainText('50 m boom', { timeout: 20000 })

  await owner.goto('/owner/bookings')
  const request_ = owner.locator('.booking-row', { hasText: model })
  await expect(request_).toContainText('Abdullah Al-Shehri')
  await request_.getByRole('button', { name: 'Approve' }).click()
  await expect(owner.locator('.alert-success')).toContainText('Approved')

  await renter.goto('/bookings')
  const booking = renter.locator('.booking-row', { hasText: model })
  await expect(booking).toContainText('Awaiting payment')
  await booking.getByRole('link', { name: 'Pay now' }).click()
  await renter.getByRole('button', { name: /test mode/ }).click()
  await expect(renter.locator('.alert-success')).toContainText('booking is confirmed')
  await expect(renter.locator('.booking-row', { hasText: model })).toContainText('Confirmed')

  const second = await login(browser, 'renter2@rentbuild.sa')
  await second.goto(`/vehicles?type=MOBILE_CRANE&city=JEDDAH&minPrice=${price}&maxPrice=${price}`)
  await second.getByRole('link', { name: model }).first().click()
  await second.getByLabel('Start date', { exact: true }).fill(isoDate(61))
  await second.getByLabel('End date', { exact: true }).fill(isoDate(64))
  await expect(second.locator('.quote')).toContainText('already booked')
  await expect(second.getByRole('button', { name: 'Request booking' })).toBeDisabled()

  const vehicleId = Number(new URL(second.url()).pathname.split('/').pop())
  const token = await apiToken(request, 'renter2@rentbuild.sa')
  const overlap = await request.post(`${API}/bookings`, {
    headers: { Authorization: `Bearer ${token}` },
    data: { vehicleId, startDate: isoDate(61), endDate: isoDate(64) },
  })
  expect(overlap.status()).toBe(409)
  expect((await overlap.json()).message).toContain('already booked')

  const admin = await login(browser, 'admin@rentbuild.sa')
  await admin.getByRole('tab', { name: 'Audit log' }).click()
  await expect(admin.locator('.audit-action', { hasText: 'BOOKING_CONFIRMED' }).first()).toBeVisible()
  const actions = await admin.locator('.audit-action').allInnerTexts()
  for (const action of ['BOOKING_CONFIRMED', 'BOOKING_APPROVED', 'BOOKING_CREATED', 'LISTING_CREATED']) {
    expect(actions).toContain(action)
  }
})

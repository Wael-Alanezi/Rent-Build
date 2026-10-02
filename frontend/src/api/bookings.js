import client from './client.js'

export async function checkAvailability(vehicleId, startDate, endDate) {
  return (await client.get(`/vehicles/${vehicleId}/availability`, { params: { startDate, endDate } })).data
}

export async function fetchBookedRanges(vehicleId) {
  return (await client.get(`/vehicles/${vehicleId}/booked-ranges`)).data
}

export async function createBooking(vehicleId, startDate, endDate) {
  return (await client.post('/bookings', { vehicleId, startDate, endDate })).data
}

export async function listMyBookings() {
  return (await client.get('/bookings/my')).data
}

export async function cancelBooking(id) {
  return (await client.patch(`/bookings/${id}/cancel`)).data
}

export async function listOwnerBookings(status) {
  return (await client.get('/owner/bookings', { params: status ? { status } : {} })).data
}

export async function approveBooking(id) {
  return (await client.patch(`/owner/bookings/${id}/approve`)).data
}

export async function rejectBooking(id) {
  return (await client.patch(`/owner/bookings/${id}/reject`)).data
}

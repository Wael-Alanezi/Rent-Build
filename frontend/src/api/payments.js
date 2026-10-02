import client from './client.js'

export async function fetchPaymentConfig() {
  return (await client.get('/payments/config')).data
}

export async function getMyBooking(id) {
  return (await client.get(`/bookings/${id}`)).data
}

export async function verifyPayment(bookingId, paymentId) {
  return (await client.post('/payments/verify', { bookingId: Number(bookingId), paymentId })).data
}

export async function payWithMock(bookingId) {
  return (await client.post(`/payments/mock/bookings/${bookingId}`)).data
}

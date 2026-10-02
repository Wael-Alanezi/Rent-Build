import client from './client.js'

export async function login(email, password) {
  const res = await client.post('/auth/login', { email, password })
  return res.data
}

export async function register(form) {
  const res = await client.post('/auth/register', form)
  return res.data
}

export async function fetchMe() {
  const res = await client.get('/auth/me')
  return res.data
}

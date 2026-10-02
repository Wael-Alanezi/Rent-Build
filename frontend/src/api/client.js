import axios from 'axios'

const client = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
})

export function errorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (error?.response?.data?.message) return error.response.data.message
  if (error?.request && !error.response) return 'Cannot reach the server. Check your connection and try again.'
  return fallback
}

export function fieldErrors(error) {
  return error?.response?.data?.fieldErrors || {}
}

export default client

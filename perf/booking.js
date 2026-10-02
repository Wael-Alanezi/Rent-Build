import http from 'k6/http'
import { check } from 'k6'

const API = __ENV.API_URL || 'http://localhost:8081/api'
const RENTERS = Number(__ENV.RENTERS || 40)
const MAX_VEHICLE = Number(__ENV.MAX_VEHICLE || 100000)

export const options = {
  scenarios: {
    booking: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 20),
      duration: __ENV.DURATION || '60s',
    },
  },
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
  thresholds: {
    'http_req_duration{step:availability}': ['p(95)>=0'],
    'http_req_duration{step:create}': ['p(95)>=0'],
  },
}

function isoDate(daysAhead) {
  const date = new Date()
  date.setDate(date.getDate() + daysAhead)
  return date.toISOString().slice(0, 10)
}

export function setup() {
  const tokens = []
  for (let i = 1; i <= RENTERS; i++) {
    const res = http.post(`${API}/auth/login`,
      JSON.stringify({ email: `perf-renter${i}@rentbuild.sa`, password: 'Password123!' }),
      { headers: { 'Content-Type': 'application/json' } })
    tokens.push(res.json('token'))
  }
  return { tokens }
}

export default function (data) {
  const token = data.tokens[(__VU - 1) % data.tokens.length]
  const vehicleId = 1 + Math.floor(Math.random() * MAX_VEHICLE)
  const start = 200 + Math.floor(Math.random() * 150)
  const startDate = isoDate(start)
  const endDate = isoDate(start + 2)

  const quote = http.get(`${API}/vehicles/${vehicleId}/availability?startDate=${startDate}&endDate=${endDate}`,
    { tags: { step: 'availability' } })
  check(quote, { 'quote ok or not listed': (r) => r.status === 200 || r.status === 404 || r.status === 400 })
  if (quote.status !== 200 || !quote.json('available')) return

  const res = http.post(`${API}/bookings`, JSON.stringify({ vehicleId, startDate, endDate }), {
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    tags: { step: 'create' },
  })
  check(res, { 'created or clear conflict': (r) => r.status === 201 || r.status === 409 })
}

export function handleSummary(data) {
  const label = __ENV.LABEL || 'booking'
  const lines = [`requests: ${data.metrics.http_reqs.values.count} (${data.metrics.http_reqs.values.rate.toFixed(1)}/s)`,
    `checks passed: ${(data.metrics.checks.values.rate * 100).toFixed(2)}%`]
  for (const key of Object.keys(data.metrics).filter((k) => k.startsWith('http_req_duration'))) {
    const v = data.metrics[key].values
    lines.push(`${key}: med ${v.med.toFixed(1)} ms, p95 ${v['p(95)'].toFixed(1)} ms, p99 ${v['p(99)'].toFixed(1)} ms`)
  }
  return { stdout: lines.join('\n') + '\n', [`/scripts/results/${label}.json`]: JSON.stringify(data, null, 2) }
}

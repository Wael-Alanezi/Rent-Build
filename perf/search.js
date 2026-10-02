import http from 'k6/http'
import { check } from 'k6'

const API = __ENV.API_URL || 'http://localhost:8081/api'
const TYPES = ['EXCAVATOR', 'BULLDOZER', 'WHEEL_LOADER', 'BACKHOE_LOADER', 'MOBILE_CRANE', 'DUMP_TRUCK',
  'CONCRETE_MIXER', 'FORKLIFT', 'ROAD_ROLLER', 'MOTOR_GRADER']
const CITIES = ['RIYADH', 'JEDDAH', 'DAMMAM', 'MAKKAH', 'MADINAH', 'KHOBAR']

export const options = {
  scenarios: {
    search: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 20),
      duration: __ENV.DURATION || '60s',
    },
  },
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{query:newest}': ['p(95)>=0'],
    'http_req_duration{query:type_city}': ['p(95)>=0'],
    'http_req_duration{query:city_price}': ['p(95)>=0'],
    'http_req_duration{query:type_dates}': ['p(95)>=0'],
  },
}

function pick(list) {
  return list[Math.floor(Math.random() * list.length)]
}

function isoDate(daysAhead) {
  const date = new Date()
  date.setDate(date.getDate() + daysAhead)
  return date.toISOString().slice(0, 10)
}

export default function () {
  const roll = Math.random()
  let query
  let name
  if (roll < 0.25) {
    name = 'newest'
    query = `size=12&page=${Math.floor(Math.random() * 3)}`
  } else if (roll < 0.5) {
    name = 'type_city'
    query = `type=${pick(TYPES)}&city=${pick(CITIES)}&size=12`
  } else if (roll < 0.75) {
    const min = 200 + Math.floor(Math.random() * 3000)
    name = 'city_price'
    query = `city=${pick(CITIES)}&minPrice=${min}&maxPrice=${min + 1500}&sort=PRICE_ASC&size=12`
  } else {
    const start = 1 + Math.floor(Math.random() * 300)
    name = 'type_dates'
    query = `type=${pick(TYPES)}&startDate=${isoDate(start)}&endDate=${isoDate(start + 3)}&size=12`
  }
  const res = http.get(`${API}/vehicles?${query}`, { tags: { query: name } })
  check(res, { 'status is 200': (r) => r.status === 200 })
}

export function handleSummary(data) {
  const label = __ENV.LABEL || 'search'
  return {
    stdout: textSummary(data),
    [`/scripts/results/${label}.json`]: JSON.stringify(data, null, 2),
  }
}

function textSummary(data) {
  const lines = [`requests: ${data.metrics.http_reqs.values.count} (${data.metrics.http_reqs.values.rate.toFixed(1)}/s)`,
    `failed: ${(data.metrics.http_req_failed.values.rate * 100).toFixed(2)}%`]
  for (const key of Object.keys(data.metrics).filter((k) => k.startsWith('http_req_duration'))) {
    const v = data.metrics[key].values
    lines.push(`${key}: med ${v.med.toFixed(1)} ms, p95 ${v['p(95)'].toFixed(1)} ms, p99 ${v['p(99)'].toFixed(1)} ms`)
  }
  return lines.join('\n') + '\n'
}

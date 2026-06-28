import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 10000
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('bankRiskToken')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

export async function login(payload) {
  const { data } = await api.post('/auth/login', payload)
  return data
}

export async function getSummary() {
  const { data } = await api.get('/dashboard/summary')
  return data
}

export async function getCharts() {
  const { data } = await api.get('/dashboard/charts')
  return data
}

export async function executeSql(payload) {
  const { data } = await api.post('/sql/execute', payload)
  return data
}

export async function getRules() {
  const { data } = await api.get('/risk/rules')
  return data
}

export async function scanRules() {
  const { data } = await api.post('/risk/scan')
  return data
}

export async function getEvents(status) {
  const { data } = await api.get('/risk/events', { params: status ? { status } : {} })
  return data
}

export async function handleEvent(id, payload) {
  const { data } = await api.put(`/risk/events/${id}/handle`, payload)
  return data
}

export function apiError(error) {
  return error?.response?.data?.message || error?.message || '请求失败'
}

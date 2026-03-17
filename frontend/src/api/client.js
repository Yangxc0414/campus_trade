export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://127.0.0.1:18081/api'
export const AUTH_STORAGE_KEY = 'campus-trade-auth'
export const AUTH_CLEARED_EVENT = 'campus-trade-auth-cleared'

export function getStoredAuth() {
  const raw = localStorage.getItem(AUTH_STORAGE_KEY)
  if (!raw) {
    return null
  }

  try {
    return JSON.parse(raw)
  } catch {
    localStorage.removeItem(AUTH_STORAGE_KEY)
    return null
  }
}

export function setStoredAuth(value) {
  localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(value))
}

export function clearStoredAuth() {
  localStorage.removeItem(AUTH_STORAGE_KEY)
}

function handleUnauthorized() {
  clearStoredAuth()
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent(AUTH_CLEARED_EVENT))
  }
}

function buildHeaders(options = {}) {
  const auth = getStoredAuth()
  const headers = new Headers(options.headers ?? {})

  if (!options.formData && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  if (auth?.token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${auth.token}`)
  }

  return headers
}

async function parseErrorResponse(response) {
  const contentType = response.headers.get('content-type') ?? ''
  if (contentType.includes('application/json')) {
    const payload = await response.json()
    return payload?.message ?? '请求失败'
  }
  const text = await response.text()
  return text || '请求失败'
}

export async function request(path, options = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method ?? 'GET',
    headers: buildHeaders(options),
    body: options.formData ? options.body : options.body ? JSON.stringify(options.body) : undefined,
  })

  if (options.responseType === 'blob') {
    if (!response.ok) {
      if (response.status === 401) {
        handleUnauthorized()
      }
      throw new Error(await parseErrorResponse(response))
    }
    return response.blob()
  }

  const contentType = response.headers.get('content-type') ?? ''
  let payload = null

  if (contentType.includes('application/json')) {
    payload = await response.json()
  } else if (response.status !== 204) {
    payload = await response.text()
  }

  if (!response.ok) {
    if (response.status === 401) {
      handleUnauthorized()
    }
    throw new Error(payload?.message ?? payload ?? '请求失败')
  }

  return payload
}

export async function requestBlob(path, options = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method ?? 'GET',
    headers: buildHeaders(options),
    body: options.formData ? options.body : options.body ? JSON.stringify(options.body) : undefined,
  })

  if (!response.ok) {
    if (response.status === 401) {
      handleUnauthorized()
    }
    throw new Error(await parseErrorResponse(response))
  }

  const disposition = response.headers.get('content-disposition') ?? ''
  const match = disposition.match(/filename\*=UTF-8''([^;]+)/i)
  const fileName = match ? decodeURIComponent(match[1]) : null

  return {
    blob: await response.blob(),
    fileName,
  }
}

export function imageUrl(productId) {
  return `${API_BASE_URL}/products/${productId}/image`
}

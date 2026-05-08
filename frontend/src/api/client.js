const CONFIGURED_API_BASE_URL = import.meta.env.VITE_API_BASE_URL?.trim()
const LOCAL_API_BASE_URLS = ['http://127.0.0.1:18081/api', 'http://127.0.0.1:18082/api']
const API_BASE_URL_CANDIDATES = CONFIGURED_API_BASE_URL ? [CONFIGURED_API_BASE_URL] : LOCAL_API_BASE_URLS
const REQUEST_TIMEOUT_MS = Number(import.meta.env.VITE_REQUEST_TIMEOUT_MS ?? 20000)
const REQUEST_TIMEOUT_MESSAGE = '请求超时，请检查后端服务是否已启动'

let resolvedApiBaseUrl = null

export const AUTH_STORAGE_KEY = 'campus-trade-auth'
export const AUTH_CLEARED_EVENT = 'campus-trade-auth-cleared'

export function getApiBaseUrl() {
  return resolvedApiBaseUrl ?? API_BASE_URL_CANDIDATES[0]
}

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

function orderedApiBaseUrls() {
  if (!resolvedApiBaseUrl) {
    return API_BASE_URL_CANDIDATES
  }
  return [resolvedApiBaseUrl, ...API_BASE_URL_CANDIDATES.filter((baseUrl) => baseUrl !== resolvedApiBaseUrl)]
}

function isRetryableNetworkError(error) {
  return error instanceof TypeError || error?.message === REQUEST_TIMEOUT_MESSAGE
}

async function fetchWithTimeout(url, options = {}) {
  const { timeoutMs = REQUEST_TIMEOUT_MS, ...fetchOptions } = options
  const controller = new AbortController()
  const timeoutId = globalThis.setTimeout(() => controller.abort(), timeoutMs)

  try {
    return await fetch(url, { ...fetchOptions, signal: controller.signal })
  } catch (error) {
    if (error?.name === 'AbortError') {
      throw new Error(REQUEST_TIMEOUT_MESSAGE)
    }
    throw error
  } finally {
    globalThis.clearTimeout(timeoutId)
  }
}

async function apiFetch(path, options = {}) {
  const candidates = orderedApiBaseUrls()
  let lastError = null

  for (let index = 0; index < candidates.length; index += 1) {
    const baseUrl = candidates[index]

    try {
      const response = await fetchWithTimeout(`${baseUrl}${path}`, options)
      resolvedApiBaseUrl = baseUrl
      return response
    } catch (error) {
      lastError = error
      if (index === candidates.length - 1 || !isRetryableNetworkError(error)) {
        throw error
      }
    }
  }

  throw lastError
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
  const response = await apiFetch(path, {
    method: options.method ?? 'GET',
    headers: buildHeaders(options),
    body: options.formData ? options.body : options.body ? JSON.stringify(options.body) : undefined,
    timeoutMs: options.timeoutMs,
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
  const response = await apiFetch(path, {
    method: options.method ?? 'GET',
    headers: buildHeaders(options),
    body: options.formData ? options.body : options.body ? JSON.stringify(options.body) : undefined,
    timeoutMs: options.timeoutMs,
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

import axios from 'axios'
import { useAuthStore } from '@/store/authStore'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
  withCredentials: true,
  timeout: 30000,
})

api.interceptors.request.use((config) => {
  const token = useAuthStore.getState().accessToken
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

let refreshPromise = null

export function refreshAccessToken() {
  if (!refreshPromise) {
    refreshPromise = axios
      .post(`${api.defaults.baseURL}/auth/refresh`, null, { withCredentials: true })
      .then(({ status, data }) => {
        if (status === 204 || !data?.accessToken) {
          throw new Error('anonymous')
        }
        useAuthStore.getState().setSession(data)
        return data.accessToken
      })
      .catch((error) => {
        useAuthStore.getState().clearSession()
        throw error
      })
      .finally(() => {
        refreshPromise = null
      })
  }
  return refreshPromise
}

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config
    const status = error.response?.status
    const isAuthCall = original?.url?.startsWith('/auth/')
    if (status === 401 && original && !original._retried && !isAuthCall && useAuthStore.getState().accessToken) {
      original._retried = true
      try {
        const token = await refreshAccessToken()
        original.headers.Authorization = `Bearer ${token}`
        return api(original)
      } catch {
        // se prodolzuva so originalnata greska
      }
    }
    return Promise.reject(error)
  },
)

export function errorMessage(error, fallback = 'Се случи грешка. Обидете се повторно.') {
  if (!error) return fallback
  if (error.response?.data?.message) return error.response.data.message
  if (error.code === 'ECONNABORTED') return 'Серверот не одговара. Обидете се повторно.'
  if (!error.response) return 'Нема врска со серверот.'
  return fallback
}

export default api

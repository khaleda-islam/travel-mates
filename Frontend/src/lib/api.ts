import axios from 'axios'
import { clearToken, getToken } from './auth-token'

// Shared HTTP client for the Spring Boot API. Every feature should import this instead of creating its own.
export const api = axios.create({
  baseURL: `${process.env.NEXT_PUBLIC_API_URL ?? 'http://localhost:8080'}/api/v1`,
})

api.interceptors.request.use((config) => {
  const token = getToken()
  if (token && !config.url?.startsWith('/auth/')) config.headers.Authorization = `Bearer ${token}`
  return config
})

// Login 401s belong to the form. Only rejected protected credentials end a session.
api.interceptors.response.use(response => response, (error) => {
  if (axios.isAxiosError(error) && error.response?.status === 401
    && error.config?.headers?.Authorization && !error.config.url?.startsWith('/auth/')) {
    // A late response from an earlier session must not clear a newer login.
    const current = getToken()
    if (!current || error.config.headers.Authorization === `Bearer ${current}`) clearToken()
  }
  return Promise.reject(error)
})

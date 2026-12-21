import { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { api } from './api'
import { getToken, setToken } from './auth-token'
function token(id = 'user-1') {
  return 'header.' + btoa(JSON.stringify({ sub: id, exp: Math.floor(Date.now() / 1000) + 100 })) + '.signature'
}
const originalAdapter = api.defaults.adapter
beforeEach(() => localStorage.clear())
afterEach(() => { api.defaults.adapter = originalAdapter })
function unauthorized(config: InternalAxiosRequestConfig) {
  return Promise.reject(new AxiosError('Unauthorized', '401', config, undefined,
    { status: 401, statusText: 'Unauthorized', data: {}, headers: {}, config }))
}
it('adds the existing JWT as a Bearer header to protected requests', async () => {
  const value = token()
  setToken(value)
  const adapter = jest.fn(async (config: InternalAxiosRequestConfig) => ({ data: {}, status: 200, statusText: 'OK', headers: {}, config }))
  api.defaults.adapter = adapter
  await api.get('/trips')
  expect(adapter.mock.calls[0][0].headers.Authorization).toBe(`Bearer ${value}`)
})
it('clears rejected credentials on protected 401s', async () => {
  setToken(token())
  api.defaults.adapter = unauthorized
  await expect(api.get('/trips')).rejects.toBeInstanceOf(AxiosError)
  expect(getToken()).toBeNull()
})
it('keeps login failures in the form without discarding a different current session', async () => {
  const value = token()
  setToken(value)
  const adapter = jest.fn(unauthorized)
  api.defaults.adapter = adapter
  await expect(api.post('/auth/login', { email: 'test@example.com', password: 'incorrect' })).rejects.toBeInstanceOf(AxiosError)
  expect(adapter.mock.calls[0][0].headers.Authorization).toBeUndefined()
  expect(getToken()).toBe(value)
})
it('does not clear a new session when an old protected request returns 401', async () => {
  setToken(token('old-user'))
  api.defaults.adapter = async config => {
    setToken(token('new-user'))
    return unauthorized(config)
  }
  await expect(api.get('/trips')).rejects.toBeInstanceOf(AxiosError)
  expect(getToken()).toBe(token('new-user'))
})

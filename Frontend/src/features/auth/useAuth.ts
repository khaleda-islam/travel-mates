import { useMutation } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { api } from '@/lib/api'

export type Credentials = { email: string; password: string }
export type Registration = Credentials & { displayName: string }
export type LoginResponse = {
  accessToken: string; tokenType: string; expiresAt: string; expiresInSeconds: number
  user: { id: string; email: string; displayName: string; verified: boolean }
  pendingInviteToken?: string
}

export function useRegister() {
  return useMutation({
    mutationFn: async (input: Registration) => (await api.post<{ userId: string; status: string }>('/auth/register', input)).data,
    retry: false, gcTime: 0,
  })
}
export function useLogin() {
  return useMutation({
    mutationFn: async (input: Credentials & { inviteToken?: string }) => (await api.post<LoginResponse>('/auth/login', input)).data,
    retry: false, gcTime: 0,
  })
}

export function describeAuthError(error: unknown, registering: boolean): string {
  if (isAxiosError(error)) {
    const status = error.response?.status
    if (!error.response) return "We couldn't reach Travel Mates. Check your connection and try again."
    if (status === 409 && registering) return 'This email already has an account. Log in instead.'
    if (status === 401) return 'That email and password do not match. Check for typing mistakes and try again.'
    if (status === 403) return 'Verify your email using the link sent when you registered, then log in.'
    if (status === 400) return 'Some details need fixing. Check your name, email and password and try again.'
    if (status === 503 && registering) return 'We could not send your verification email. Your account may already exist. Try logging in or check your inbox before registering again.'
    if (status === 429) return 'Too many attempts. Wait a moment before trying again.'
  }
  return 'Something went wrong. Please try again in a moment.'
}

import { useMutation } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { api } from '@/lib/api'

// US-004 / FR-004. Shapes follow specs/contracts/interfaces.md (Invite links).
export type InviteLink = {
  inviteUrl: string
  expiresAt: string // ISO instant, exactly seven days after generation
}

// Creating a link replaces any earlier one, so "Create" and "Make a new link" share this call.
export function useGenerateInvite(tripId: string) {
  return useMutation({
    mutationFn: async () => (await api.post<InviteLink>(`/trips/${encodeURIComponent(tripId)}/invites`)).data,
  })
}

export function useRevokeInvite(tripId: string) {
  return useMutation({
    mutationFn: async () => {
      await api.delete(`/trips/${encodeURIComponent(tripId)}/invites/active`)
    },
  })
}

// Plain-language reason an invite action failed. Never shows status codes.
export function describeInviteError(error: unknown): string {
  if (isAxiosError(error)) {
    if (!error.response) return "We couldn't reach Travel Mates. Check your connection and try again."
    if (error.response.status === 401) return 'Your session has ended. Log in again to continue.'
    if (error.response.status === 403) return 'Only the trip organizer can manage the invite link.'
    if (error.response.status === 404) return "We couldn't find this trip."
  }
  return 'Something went wrong on our side. Try again in a moment.'
}

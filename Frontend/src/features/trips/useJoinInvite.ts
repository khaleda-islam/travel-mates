import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { api } from '@/lib/api'
import { tripsQueryKey } from '@/components/trips/useTrips'

// US-005 / FR-005. Shapes follow specs/contracts/interfaces.md (Invite links).
export type InvitePreview = {
  tripName: string
  destination: string | null
  startDate: string | null
  endDate: string | null
}

export type JoinResult = {
  tripId: string
  userId: string
  role: 'ORGANIZER' | 'MEMBER'
  status: 'ACTIVE' | 'REMOVED'
}

// Invite tokens are 32 random bytes as unpadded Base64URL.
export const isWellFormedInviteToken = (token: string) => /^[A-Za-z0-9_-]{43}$/.test(token)

export type JoinProblem = 'invalid' | 'removed' | 'session' | 'network' | 'unknown'

export function joinProblem(error: unknown): JoinProblem {
  if (isAxiosError(error)) {
    if (!error.response) return 'network'
    if (error.response.status === 404) return 'invalid'
    if (error.response.status === 403) return 'removed'
    if (error.response.status === 401) return 'session'
  }
  return 'unknown'
}

export const joinProblemMessage: Record<JoinProblem, string> = {
  invalid: 'This invitation link is no longer valid. Ask the trip organizer to send you a new one.',
  removed: 'You can no longer join this trip. Ask the trip organizer for help.',
  session: 'Your session has ended. Log in again to join.',
  network: "We couldn't reach Travel Mates. Check your connection and try again.",
  unknown: 'Something went wrong on our side. Try again in a moment.',
}

export function useInvitePreview(token: string) {
  return useQuery({
    queryKey: ['invite-preview', token],
    queryFn: async () => (await api.get<InvitePreview>(`/invites/${encodeURIComponent(token)}`)).data,
    enabled: isWellFormedInviteToken(token),
    // A bad link will not become good on retry; only retry connection problems.
    retry: (failureCount, error) => failureCount < 1 && joinProblem(error) === 'network',
    // Never serve a revoked link's overview from cache.
    gcTime: 0,
  })
}

export function useJoinTrip(token: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async () => (await api.post<JoinResult>(`/invites/${encodeURIComponent(token)}/join`)).data,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tripsQueryKey }),
  })
}

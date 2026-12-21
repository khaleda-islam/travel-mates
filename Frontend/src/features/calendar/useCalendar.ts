import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { api } from '@/lib/api'

// US-013 / FR-013. Shapes follow specs/contracts/interfaces.md (Calendar) and the backend CalendarEventResponse.
export type CalendarEvent = {
  id: string
  tripId: string
  title: string
  startAt: string // ISO instant
  endAt: string
  location: string | null
  notes: string | null
  createdBy: string
  createdAt: string
}

export type CreateEventInput = {
  title: string
  startAt: string
  endAt: string
  location?: string
  notes?: string
}

type EventPage = { content: CalendarEvent[]; totalElements: number }

export const TITLE_MAX = 100
export const LOCATION_MAX = 150
// The backend allows at most 100 per page; a trip rarely has more, and the screen says when it shows only part.
const PAGE_SIZE = 100

export const eventsQueryKey = (tripId: string) => ['trips', tripId, 'events'] as const

// The server returns events in chronological order, so the screen keeps that order.
export function useEvents(tripId: string) {
  return useQuery({
    queryKey: eventsQueryKey(tripId),
    queryFn: async () => {
      const { data } = await api.get<EventPage>(`/trips/${encodeURIComponent(tripId)}/events`, {
        params: { size: PAGE_SIZE },
      })
      return data
    },
    // Access and not-found answers won't change on retry; only retry connection problems.
    retry: (failureCount, error) => failureCount < 1 && eventLoadProblem(error) === 'network',
  })
}

export function useCreateEvent(tripId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (input: CreateEventInput) =>
      (await api.post<CalendarEvent>(`/trips/${encodeURIComponent(tripId)}/events`, input)).data,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: eventsQueryKey(tripId) }),
  })
}

// US-014: an event and its shared cost, saved together (PR #78, POST /trips/{id}/events-with-expense).
// The server splits the cost equally across active members; custom splits are US-009.
export type CreateEventWithCostInput = CreateEventInput & {
  description: string
  amountCents: number
  expenseDate: string // YYYY-MM-DD
  payerMemberId: string
  idempotencyKey: string
}

// A retry with the same idempotencyKey returns the saved expense with "event": null, which still means success.
export type EventWithCost = { event: CalendarEvent | null; expense: { id: string; amountCents: number } }

export function useCreateEventWithCost(tripId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (input: CreateEventWithCostInput) =>
      (await api.post<EventWithCost>(`/trips/${encodeURIComponent(tripId)}/events-with-expense`, input)).data,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['trips', tripId] }),
  })
}

export type TripMember = { id: string; name: string }

// Who can pay: the active members listed by GET /trips/{id}/balances (memberId is the membership id).
export function useTripMembers(tripId: string, enabled: boolean) {
  return useQuery({
    queryKey: ['trips', tripId, 'members'],
    enabled,
    queryFn: async (): Promise<TripMember[]> => {
      const { data } = await api.get<{ balances?: { memberId: string; displayName: string }[] }>(
        `/trips/${encodeURIComponent(tripId)}/balances`,
      )
      return (data.balances ?? []).map((b) => ({ id: String(b.memberId), name: String(b.displayName) }))
    },
  })
}

// "12", "12.5" or "12.50" dollars -> whole cents, without floating-point rounding. Anything else is null.
export function dollarsToCents(text: string): number | null {
  const match = /^(\d{1,7})(?:\.(\d{1,2}))?$/.exec(text.trim())
  if (!match) return null
  return Number(match[1]) * 100 + Number((match[2] ?? '').padEnd(2, '0'))
}

export function newRequestId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) return crypto.randomUUID()
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}

export type EventLoadProblem ='forbidden' | 'notFound' | 'network' | 'unknown'

export function eventLoadProblem(error: unknown): EventLoadProblem {
  if (isAxiosError(error)) {
    if (!error.response) return 'network'
    if (error.response.status === 403) return 'forbidden'
    if (error.response.status === 404) return 'notFound'
  }
  return 'unknown'
}

// Plain-language reason adding an event failed. Never shows status codes or stack traces.
export function describeEventError(error: unknown): string {
  if (isAxiosError(error)) {
    const status = error.response?.status
    if (status === 400) {
      // The backend's 400 messages are already written for people (for example "outside the trip dates").
      const message = error.response?.data?.message
      return typeof message === 'string' && message ? message : 'Some details need fixing. Check the event and try again.'
    }
    if (status === 401) return 'Your session has ended. Log in again to continue.'
    if (status === 403) return 'Only members of this trip can add events.'
    if (status === 404) return "We couldn't find this trip."
    if (!error.response) return "We couldn't reach Travel Mates. Check your connection and try again."
  }
  return 'Something went wrong on our side. Your event is still here, so try again in a moment.'
}

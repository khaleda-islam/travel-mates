import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { api } from '@/lib/api'

// US-003 / FR-026. Shapes follow specs/contracts/interfaces.md and the backend TripResponse.
export type TripRole = 'ORGANIZER' | 'MEMBER'

export type Trip = {
  id: string
  name: string
  // Ready-to-show text: "City, Country", the country alone, or an older free-text destination.
  destination: string | null
  countryId?: number | null
  countryName?: string | null
  cityId?: number | null
  cityName?: string | null
  startDate: string | null // ISO date, e.g. "2026-08-01"
  endDate: string | null
  createdAt: string
  // The caller's role. Sent when a single trip is opened or created, not in the trips list.
  role?: TripRole | null
}

// The same shape creates a trip and edits one. The destination comes from the standard lists, as ids.
export type CreateTripInput = {
  name: string
  countryId?: number
  cityId?: number
  startDate?: string
  endDate?: string
}

export type Country = { id: number; isoCode: string; name: string }
export type City = { id: number; name: string }

// GET /trips returns a Spring Data page; the trips are in `content`, newest first.
type Page<T> = {
  content: T[]
  totalElements: number
}

export const tripsQueryKey = ['trips'] as const

export function useTrips() {
  return useQuery({
    queryKey: tripsQueryKey,
    queryFn: async () => (await api.get<Page<Trip>>('/trips')).data.content,
    retry: 1,
  })
}

export type TripLoadProblem = 'forbidden' | 'notFound' | 'network' | 'unknown'

// Why a single trip couldn't load. 401 is handled globally: api.ts clears the token and RequireSession sends the user to login.
export function tripLoadProblem(error: unknown): TripLoadProblem {
  if (isAxiosError(error)) {
    if (!error.response) return 'network'
    if (error.response.status === 403) return 'forbidden'
    if (error.response.status === 400 || error.response.status === 404) return 'notFound'
  }
  return 'unknown'
}

// Shares the ['trips'] prefix so creating a trip also refreshes open workspaces.
export function useTrip(tripId: string) {
  return useQuery({
    queryKey: [...tripsQueryKey, tripId],
    queryFn: async () => (await api.get<Trip>(`/trips/${encodeURIComponent(tripId)}`)).data,
    // Access and not-found answers won't change on retry; only retry connection problems.
    retry: (failureCount, error) => failureCount < 1 && ['network', 'unknown'].includes(tripLoadProblem(error)),
  })
}

export function useCreateTrip() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (input: CreateTripInput) => (await api.post<Trip>('/trips', input)).data,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tripsQueryKey }),
  })
}

const locationsQueryKey = ['locations'] as const

// A dropdown must never crash on an unexpected answer, so anything that isn't a list is treated as empty.
function asList<T>(data: unknown): T[] {
  return Array.isArray(data) ? (data as T[]) : []
}

// The country list never changes while the app is open, so it is fetched once.
export function useCountries() {
  return useQuery({
    queryKey: [...locationsQueryKey, 'countries'],
    queryFn: async () => asList<Country>((await api.get<Country[]>('/locations/countries')).data),
    staleTime: Infinity,
    retry: 1,
  })
}

// Cities of one country. Waits until a country is chosen.
export function useCities(countryId: number | null) {
  return useQuery({
    queryKey: [...locationsQueryKey, 'countries', countryId, 'cities'],
    queryFn: async () => asList<City>((await api.get<City[]>(`/locations/countries/${countryId}/cities`)).data),
    enabled: countryId !== null,
    staleTime: Infinity,
    retry: 1,
  })
}

// Saves new details for a trip. Only the organizer is allowed; everyone else gets a 403.
export function useUpdateTrip(tripId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (input: CreateTripInput) =>
      (await api.put<Trip>(`/trips/${encodeURIComponent(tripId)}`, input)).data,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tripsQueryKey }),
  })
}

export type TripFieldErrors = Partial<Record<keyof CreateTripInput, string>>

// Cross-field checks in the backend's CreateTripRequest report under their own names; show them on the date fields.
const serverFieldToFormField: Record<string, keyof CreateTripInput> = {
  name: 'name',
  countryId: 'countryId',
  cityId: 'cityId',
  countrySetWhenCityIs: 'cityId',
  startDate: 'startDate',
  endDate: 'endDate',
  startDateSetWhenEndDateIs: 'startDate',
  dateRangeValid: 'endDate',
}

// Turns an API failure into plain language for the form. Never surfaces status codes or stack traces.
export function describeTripError(error: unknown): { message: string; fieldErrors: TripFieldErrors } {
  if (isAxiosError(error)) {
    const status = error.response?.status
    if (status === 400) {
      const fieldErrors: TripFieldErrors = {}
      const errors: { field?: string; defaultMessage?: string }[] = error.response?.data?.errors ?? []
      for (const e of errors) {
        const field = e.field && serverFieldToFormField[e.field]
        if (field && e.defaultMessage) fieldErrors[field] = e.defaultMessage
      }
      // The location check answers with one plain sentence instead of a list of fields.
      const sentence = error.response?.data?.message
      if (errors.length === 0 && typeof sentence === 'string' && sentence) return { message: sentence, fieldErrors }
      return { message: 'Some details need fixing. Check the highlighted fields.', fieldErrors }
    }
    if (status === 401) return { message: 'Your session has ended. Log in again to continue.', fieldErrors: {} }
    if (status === 403) return { message: 'Only the trip organizer can change these details.', fieldErrors: {} }
    if (status === 404) return { message: "We couldn't find this trip. It may have been removed.", fieldErrors: {} }
    if (!error.response) return { message: "We couldn't reach Travel Mates. Check your connection and try again.", fieldErrors: {} }
  }
  return { message: "Something went wrong on our side. Your details are still here, so try again in a moment.", fieldErrors: {} }
}

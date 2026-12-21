import { useQuery } from '@tanstack/react-query'
import { api } from '@/lib/api'

// GET /trips/{id}/media: the files in the trip's storage folder, with short-lived signed view links.
export type MediaItem = {
  objectKey: string
  fileName: string
  contentType: string
  sizeBytes: number
  uploadedAt: string
  viewUrl: string
  downloadUrl: string
  // The user id of the person who added it. Only that person sees Delete.
  uploadedBy?: string | null
}

export const tripMediaKey = (tripId: string) => ['trips', tripId, 'media'] as const

// Shared by the trip cards, the workspace banner and the Photos summary, so each trip's list loads once.
// A trip without storage set up simply has no photos, so failures are not retried.
export function useTripMedia(tripId: string) {
  return useQuery({
    queryKey: tripMediaKey(tripId),
    queryFn: async () => {
      const data = (await api.get<MediaItem[]>(`/trips/${encodeURIComponent(tripId)}/media`)).data
      return Array.isArray(data) ? data : []
    },
    retry: false,
    // Signed links last 15 minutes; refresh the list well before they run out.
    staleTime: 5 * 60 * 1000,
  })
}

export const isVideo = (item: Pick<MediaItem, 'contentType'>) => item.contentType?.startsWith('video/') ?? false

// The newest photo (not video), used as the trip's cover picture.
export function coverPhoto(items: MediaItem[] | undefined): MediaItem | null {
  if (!items) return null
  let newest: MediaItem | null = null
  for (const item of items) {
    if (isVideo(item) || !item.viewUrl) continue
    if (!newest || (Date.parse(item.uploadedAt) || 0) > (Date.parse(newest.uploadedAt) || 0)) newest = item
  }
  return newest
}

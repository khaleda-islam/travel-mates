'use client'

import axios from 'axios'
import { useParams } from 'next/navigation'
import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, noticeClass } from '@/components/ui/styles'
import { useFocusTrap } from '@/components/ui/useFocusTrap'
import { api } from '@/lib/api'
import { currentUserId } from '@/lib/auth-token'
import { isVideo, tripMediaKey, type MediaItem as RemoteMediaItem } from './useTripMedia'

// A gallery item; just-uploaded files show from a local preview until the server lists them.
type MediaItem = RemoteMediaItem & { previewUrl?: string }

type SignResponse = {
  objectKey: string
  uploadUrl: string
  headers?: Record<string, string>
  publicUrl?: string | null
}

type UploadJob = {
  id: string
  fileName: string
  progress: number
  status: 'uploading' | 'done' | 'error'
  message?: string
}

const MAX_FILE_SIZE = 25 * 1024 * 1024
const ACCEPTED_CONTENT_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp', 'video/mp4'])

function getUploadContentType(file: File): string | null {
  const extension = file.name.split('.').pop()?.toLowerCase()

  const extensionTypes: Record<string, string> = {
    jpg: 'image/jpeg',
    jpeg: 'image/jpeg',
    png: 'image/png',
    webp: 'image/webp',
    mp4: 'video/mp4',
  }

  const inferredType = extension ? extensionTypes[extension] : undefined
  const declaredType = file.type.toLowerCase().split(';')[0]
  const contentType = inferredType ?? declaredType

  return ACCEPTED_CONTENT_TYPES.has(contentType) ? contentType : null
}

function createId(): string {
  return `${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function sortNewestFirst(items: MediaItem[]): MediaItem[] {
  return [...items].sort((a, b) => (Date.parse(b.uploadedAt) || 0) - (Date.parse(a.uploadedAt) || 0))
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

function getDayLabel(uploadedAt: string): string {
  const date = new Date(uploadedAt)
  if (Number.isNaN(date.getTime())) return 'Earlier'

  const today = new Date()
  const yesterday = new Date()
  yesterday.setDate(today.getDate() - 1)

  if (date.toDateString() === today.toDateString()) return 'Today'
  if (date.toDateString() === yesterday.toDateString()) return 'Yesterday'

  return date.toLocaleDateString(undefined, { month: 'long', day: 'numeric' })
}

function formatUploadedAt(uploadedAt: string): string {
  const date = new Date(uploadedAt)
  if (Number.isNaN(date.getTime())) return ''

  return date.toLocaleString(undefined, { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' })
}

// Plain-language messages only; server and storage error text is never shown as-is.
function describeError(error: unknown, fallback: string): string {
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return "We couldn't reach Travel Mates or the photo storage. Check your connection and try again."
    }
    if (error.response.status === 403) return 'Only members of this trip can see and add photos.'
    if (error.response.status === 400 || error.response.status === 413) {
      return "This file can't be uploaded. Choose a JPEG, PNG, WebP or MP4 file up to 25 MB."
    }
  }
  return fallback
}

const iconButton =
  'flex size-11 items-center justify-center rounded-full outline-none hover:bg-white/15 focus-visible:ring-2 focus-visible:ring-white'

// US-016 / US-017 / US-025: the shared trip gallery with direct-to-storage uploads.
export function PhotosView() {
  const { tripId } = useParams<{ tripId: string }>()
  const queryClient = useQueryClient()

  const [media, setMedia] = useState<MediaItem[]>([])
  const [jobs, setJobs] = useState<UploadJob[]>([])
  const [loading, setLoading] = useState(true)
  const [refreshing, setRefreshing] = useState(false)
  const [galleryError, setGalleryError] = useState<string | null>(null)
  const [isDragging, setIsDragging] = useState(false)
  const [selectedObjectKey, setSelectedObjectKey] = useState<string | null>(null)
  // Deleting asks once first. These hold the photo being asked about, so they reset when another photo opens.
  const [confirmDeleteKey, setConfirmDeleteKey] = useState<string | null>(null)
  const [deletingKey, setDeletingKey] = useState<string | null>(null)
  const [deleteError, setDeleteError] = useState<{ key: string; message: string } | null>(null)

  // Decides who sees Delete. The backend checks the uploader again on every delete.
  const signedInUserId = useMemo(() => currentUserId(), [])

  const fileInputRef = useRef<HTMLInputElement>(null)
  const objectUrlsRef = useRef<Set<string>>(new Set())
  const swipeStartXRef = useRef<number | null>(null)
  const viewerRef = useRef<HTMLDivElement>(null)

  // Merge the server's list with files that are still showing from a local preview.
  const applyGallery = useCallback(
    (remoteItems: MediaItem[]) => {
      setMedia((current) => {
        const remoteKeys = new Set(remoteItems.map((item) => item.objectKey))
        const localOnly = current.filter((item) => item.previewUrl && !remoteKeys.has(item.objectKey))

        return sortNewestFirst([...remoteItems, ...localOnly])
      })
      setGalleryError(null)
      setLoading(false)
      setRefreshing(false)
      // The trip cards, banner and Photos summary share this list.
      void queryClient.invalidateQueries({ queryKey: tripMediaKey(tripId) })
    },
    [tripId, queryClient],
  )

  const failGallery = useCallback((error: unknown) => {
    setGalleryError(describeError(error, "We couldn't load the trip gallery. Try again in a moment."))
    setLoading(false)
    setRefreshing(false)
  }, [])

  const fetchGallery = useCallback(async () => {
    const response = await api.get<MediaItem[]>(`/trips/${encodeURIComponent(tripId)}/media`)
    return Array.isArray(response.data) ? response.data : []
  }, [tripId])

  const loadGallery = useCallback(async () => {
    setRefreshing(true)
    setGalleryError(null)
    try {
      applyGallery(await fetchGallery())
    } catch (error) {
      failGallery(error)
    }
  }, [fetchGallery, applyGallery, failGallery])

  useEffect(() => {
    let active = true
    fetchGallery().then(
      (items) => active && applyGallery(items),
      (error) => active && failGallery(error),
    )
    return () => {
      active = false
    }
  }, [fetchGallery, applyGallery, failGallery])

  useEffect(() => {
    const urls = objectUrlsRef.current
    return () => {
      urls.forEach((url) => URL.revokeObjectURL(url))
      urls.clear()
    }
  }, [])

  // Lock background scroll when the viewer is open
  useEffect(() => {
    if (!selectedObjectKey) return
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.body.style.overflow = previousOverflow
    }
  }, [selectedObjectKey])

  const groupedMedia = useMemo(() => {
    const groups: { label: string; items: MediaItem[] }[] = []

    for (const item of sortNewestFirst(media)) {
      const label = getDayLabel(item.uploadedAt)
      const lastGroup = groups[groups.length - 1]

      if (lastGroup?.label === label) lastGroup.items.push(item)
      else groups.push({ label, items: [item] })
    }

    return groups
  }, [media])

  const selectedIndex = selectedObjectKey ? media.findIndex((item) => item.objectKey === selectedObjectKey) : -1
  const selectedItem = selectedIndex >= 0 ? media[selectedIndex] : null
  const canDeleteSelected =
    !!signedInUserId && !!selectedItem?.uploadedBy && selectedItem.uploadedBy.toLowerCase() === signedInUserId.toLowerCase()
  // T-025: keyboard focus stays in the viewer and returns to the photo that was opened (Esc is handled below).
  useFocusTrap(viewerRef, selectedItem !== null)
  const activeUploadCount = jobs.filter((job) => job.status === 'uploading').length

  function updateJob(id: string, changes: Partial<UploadJob>) {
    setJobs((current) => current.map((job) => (job.id === id ? { ...job, ...changes } : job)))
  }

  async function uploadOne(file: File, contentType: string, jobId: string) {
    try {
      const signResponse = await api.post<SignResponse>(`/trips/${encodeURIComponent(tripId)}/media/sign`, {
        fileName: file.name,
        contentType,
      })

      const signed = signResponse.data
      const headers: Record<string, string> = {}

      for (const [name, value] of Object.entries(signed.headers ?? {})) {
        if (name.toLowerCase() !== 'host' && value) headers[name] = value
      }

      const contentTypeHeader = Object.keys(headers).find((name) => name.toLowerCase() === 'content-type')
      headers[contentTypeHeader ?? 'Content-Type'] = contentType

      await axios.put(signed.uploadUrl, file, {
        headers,
        onUploadProgress: (event) => {
          const total = event.total || file.size
          const progress = total ? Math.min(99, Math.round((event.loaded / total) * 100)) : 0

          updateJob(jobId, { progress })
        },
      })

      updateJob(jobId, { status: 'done', progress: 100, message: 'Uploaded' })

      const previewUrl = URL.createObjectURL(file)
      objectUrlsRef.current.add(previewUrl)

      const localItem: MediaItem = {
        objectKey: signed.objectKey,
        fileName: file.name,
        contentType,
        sizeBytes: file.size,
        uploadedAt: new Date().toISOString(),
        viewUrl: previewUrl,
        downloadUrl: previewUrl,
        previewUrl,
        uploadedBy: signedInUserId,
      }

      setMedia((current) =>
        sortNewestFirst([localItem, ...current.filter((item) => item.objectKey !== localItem.objectKey)]),
      )
    } catch (error) {
      updateJob(jobId, { status: 'error', message: describeError(error, 'Upload failed. Please try again.') })
    }
  }

  async function handleSelectedFiles(files: File[]) {
    if (!files.length) return

    const newJobs: UploadJob[] = []
    const validUploads: { file: File; contentType: string; jobId: string }[] = []

    for (const file of files) {
      const jobId = createId()
      const contentType = getUploadContentType(file)

      if (file.size > MAX_FILE_SIZE) {
        newJobs.push({
          id: jobId,
          fileName: file.name,
          progress: 0,
          status: 'error',
          message: `Too large (${formatBytes(file.size)}). Each file must be 25 MB or less.`,
        })
      } else if (!contentType) {
        newJobs.push({
          id: jobId,
          fileName: file.name,
          progress: 0,
          status: 'error',
          message: 'Unsupported file. Choose a JPEG, PNG, WebP, or MP4 file.',
        })
      } else {
        newJobs.push({ id: jobId, fileName: file.name, progress: 0, status: 'uploading' })
        validUploads.push({ file, contentType, jobId })
      }
    }

    setJobs((current) => [...newJobs, ...current])

    await Promise.all(validUploads.map(({ file, contentType, jobId }) => uploadOne(file, contentType, jobId)))

    if (validUploads.length) await loadGallery()
  }

  async function deleteSelected() {
    if (!selectedItem) return
    const { objectKey, previewUrl } = selectedItem

    setDeletingKey(objectKey)
    setDeleteError(null)
    try {
      await api.delete(`/trips/${encodeURIComponent(tripId)}/media`, { params: { objectKey } })

      if (previewUrl) {
        URL.revokeObjectURL(previewUrl)
        objectUrlsRef.current.delete(previewUrl)
      }
      setMedia((current) => current.filter((item) => item.objectKey !== objectKey))
      setSelectedObjectKey(null)
      setConfirmDeleteKey(null)
      void queryClient.invalidateQueries({ queryKey: tripMediaKey(tripId) })
    } catch (error) {
      const status = axios.isAxiosError(error) ? error.response?.status : undefined
      setDeleteError({
        key: objectKey,
        message:
          status === 403
            ? 'Only the person who added this photo can delete it.'
            : describeError(error, "We couldn't delete this photo. Try again."),
      })
    } finally {
      setDeletingKey(null)
    }
  }

  function moveViewer(direction: -1 | 1) {
    if (selectedIndex < 0 || media.length < 2) return

    const nextIndex = (selectedIndex + direction + media.length) % media.length
    setSelectedObjectKey(media[nextIndex].objectKey)
  }

  useEffect(() => {
    if (!selectedObjectKey) return

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setSelectedObjectKey(null)
        return
      }
      if ((event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') || media.length < 2) return
      event.preventDefault()
      const currentIndex = media.findIndex((item) => item.objectKey === selectedObjectKey)
      if (currentIndex < 0) return
      const step = event.key === 'ArrowLeft' ? -1 : 1
      setSelectedObjectKey(media[(currentIndex + step + media.length) % media.length].objectKey)
    }

    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [media, selectedObjectKey])

  return (
    <main className="flex flex-col gap-6 px-5 pt-2 pb-10 sm:px-8">
      <header className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div className="space-y-1">
          <h1 className="font-display text-4xl leading-none font-bold tracking-tight">Photos</h1>
          <p className="text-sm text-muted-foreground">Full-quality photos and videos for your trip.</p>
        </div>

        <div className="flex items-center gap-2">
          <Button type="button" variant="secondary" onClick={() => void loadGallery()} disabled={refreshing}>
            <Icon name="refresh" className={refreshing ? 'size-4 animate-spin' : 'size-4'} />
            {refreshing ? 'Refreshing…' : 'Refresh'}
          </Button>
          <Button type="button" onClick={() => fileInputRef.current?.click()}>
            <Icon name="plus" />
            Add photos
          </Button>
        </div>
      </header>

      <input
        ref={fileInputRef}
        className="sr-only"
        type="file"
        multiple
        accept="image/jpeg,image/png,image/webp,video/mp4,.jpg,.jpeg,.png,.webp,.mp4"
        aria-label="Choose photos and videos to upload"
        onChange={(event) => {
          const files = Array.from(event.currentTarget.files ?? [])
          event.currentTarget.value = ''
          void handleSelectedFiles(files)
        }}
      />

      {/* Compact drag-and-drop strip so photos stay above the fold */}
      <section
        aria-label="Add trip photos and videos"
        onDragEnter={(event) => {
          event.preventDefault()
          setIsDragging(true)
        }}
        onDragOver={(event) => {
          event.preventDefault()
          setIsDragging(true)
        }}
        onDragLeave={() => setIsDragging(false)}
        onDrop={(event) => {
          event.preventDefault()
          setIsDragging(false)
          void handleSelectedFiles(Array.from(event.dataTransfer.files))
        }}
        className={`flex flex-col items-center justify-between gap-4 rounded-bubble border-2 border-dashed px-5 py-5 text-center transition-colors sm:flex-row sm:text-left ${
          isDragging ? 'border-primary bg-primary-soft' : 'border-input/60 bg-surface'
        }`}
      >
        <div className="flex flex-col items-center gap-3 sm:flex-row">
          <span className="flex size-11 items-center justify-center rounded-xl bg-primary-soft text-primary">
            <Icon name="upload" className="size-5" />
          </span>
          <div className="space-y-0.5">
            <p className="text-sm font-semibold">Drop files here or browse your device</p>
            <p className="text-xs text-muted-foreground">JPEG, PNG, WebP or MP4 · up to 25 MB each</p>
          </div>
        </div>

        <Button type="button" variant="secondary" onClick={() => fileInputRef.current?.click()} className="shrink-0">
          Choose files
        </Button>
      </section>

      {jobs.length > 0 && (
        <section aria-label="Upload progress" className={`${card} p-4 sm:p-5`}>
          <div className="mb-3 flex items-center justify-between gap-3">
            <h2 className="text-sm font-bold">
              {activeUploadCount > 0 ? `Uploading ${activeUploadCount} ${activeUploadCount === 1 ? 'file' : 'files'}` : 'Recent uploads'}
            </h2>
            {jobs.some((job) => job.status !== 'uploading') && (
              <button
                type="button"
                onClick={() => setJobs((current) => current.filter((job) => job.status === 'uploading'))}
                className="-my-3 inline-flex min-h-11 items-center px-2 text-xs font-semibold text-primary hover:underline"
              >
                Clear finished
              </button>
            )}
          </div>

          <ul className="space-y-3">
            {jobs.map((job) => (
              <li key={job.id}>
                <div className="mb-1 flex items-center justify-between gap-3 text-xs">
                  <span className="min-w-0 truncate font-medium">{job.fileName}</span>
                  <span className={`shrink-0 font-semibold ${job.status === 'error' ? 'text-danger' : 'text-primary'}`}>
                    {job.status === 'done' ? '100%' : job.status === 'error' ? 'Failed' : `${job.progress}%`}
                  </span>
                </div>

                <div
                  className="h-1.5 overflow-hidden rounded-full bg-muted"
                  role="progressbar"
                  aria-label={`Upload progress for ${job.fileName}`}
                  aria-valuemin={0}
                  aria-valuemax={100}
                  aria-valuenow={job.status === 'done' ? 100 : job.progress}
                >
                  <div
                    className={`h-full rounded-full transition-[width] ${job.status === 'error' ? 'bg-danger' : 'bg-primary'}`}
                    style={{ width: `${job.status === 'done' ? 100 : job.progress}%` }}
                  />
                </div>

                {job.message && (
                  <p className={`mt-1 text-xs ${job.status === 'error' ? 'text-danger' : 'text-muted-foreground'}`}>{job.message}</p>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="font-display text-2xl leading-tight font-bold tracking-tight">Trip gallery</h2>
          <span className="rounded-full bg-muted px-2.5 py-0.5 font-mono text-[11px] font-medium text-muted-foreground">
            {media.length} {media.length === 1 ? 'item' : 'items'}
          </span>
        </div>

        {galleryError && (
          <div role="alert" className={`${noticeClass('danger')} flex flex-wrap items-center justify-between gap-3`}>
            <p>{galleryError}</p>
            <button type="button" onClick={() => void loadGallery()} className="inline-flex min-h-11 items-center px-2 font-semibold underline">
              Try again
            </button>
          </div>
        )}

        {loading && media.length === 0 ? (
          <div className="grid grid-cols-3 gap-2 sm:grid-cols-4 lg:grid-cols-6">
            {[0, 1, 2, 3, 4, 5].map((i) => (
              <div key={i} className="aspect-square animate-pulse rounded-xl bg-muted" />
            ))}
          </div>
        ) : media.length === 0 ? (
          !galleryError && (
            <div className={`${card} flex flex-col items-start gap-3 border-dashed p-6 sm:p-8`}>
              <span className="flex size-12 items-center justify-center rounded-xl bg-primary-soft text-primary">
                <Icon name="image" className="size-6" />
              </span>
              <p className="font-display text-2xl font-bold tracking-tight">No photos yet</p>
              <p className="text-muted-foreground">Add photos or videos to start your shared trip gallery.</p>
            </div>
          )
        ) : (
          <div className="space-y-6">
            {groupedMedia.map((group) => (
              <div key={group.label} className="space-y-2.5">
                <div className="flex items-center gap-3">
                  <h3 className="font-mono text-[11px] font-medium uppercase tracking-[0.14em] text-muted-foreground">{group.label}</h3>
                  <div className="h-px flex-1 bg-border" aria-hidden="true" />
                </div>

                <div className="grid grid-cols-3 gap-2 sm:grid-cols-4 lg:grid-cols-6">
                  {group.items.map((item) => (
                    <button
                      key={item.objectKey}
                      type="button"
                      onClick={() => setSelectedObjectKey(item.objectKey)}
                      aria-label={`Open ${item.fileName}`}
                      className="group relative aspect-square overflow-hidden rounded-xl border border-border bg-muted text-left focus-visible:outline-none focus-visible:ring-3 focus-visible:ring-primary"
                    >
                      {isVideo(item) ? (
                        <video
                          src={item.previewUrl ?? item.viewUrl}
                          preload="metadata"
                          muted
                          playsInline
                          className="h-full w-full object-cover transition group-hover:scale-105"
                        />
                      ) : (
                        // eslint-disable-next-line @next/next/no-img-element
                        <img
                          src={item.previewUrl ?? item.viewUrl}
                          alt={item.fileName}
                          loading="lazy"
                          className="h-full w-full object-cover transition group-hover:scale-105"
                        />
                      )}

                      {isVideo(item) && (
                        <span className="absolute top-1.5 left-1.5 rounded-md bg-foreground/80 px-1.5 py-0.5 text-[10px] font-semibold tracking-wide text-primary-foreground">
                          VIDEO
                        </span>
                      )}

                      <span className="absolute inset-x-0 bottom-0 truncate bg-linear-to-t from-foreground/75 to-transparent px-2 pt-5 pb-1.5 text-left text-[11px] font-medium text-primary-foreground opacity-0 transition group-hover:opacity-100">
                        {item.fileName}
                      </span>
                    </button>
                  ))}
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {selectedItem && (
        <div
          ref={viewerRef}
          tabIndex={-1}
          role="dialog"
          aria-modal="true"
          aria-label={`Photo viewer: ${selectedItem.fileName}`}
          className="fixed inset-0 z-50 flex flex-col bg-foreground/95 text-primary-foreground backdrop-blur-xs"
        >
          <header className="flex shrink-0 items-center justify-between gap-3 px-4 py-3 sm:px-6">
            <button type="button" onClick={() => setSelectedObjectKey(null)} aria-label="Close photo viewer" className={iconButton}>
              <Icon name="close" className="size-5" />
            </button>

            <p className="min-w-0 flex-1 truncate text-center text-sm font-semibold">
              {selectedIndex + 1} of {media.length} · {selectedItem.fileName}
            </p>

            <div className="flex shrink-0 items-center gap-2">
              {canDeleteSelected && confirmDeleteKey !== selectedItem.objectKey && (
                <button
                  type="button"
                  onClick={() => {
                    setDeleteError(null)
                    setConfirmDeleteKey(selectedItem.objectKey)
                  }}
                  aria-label={`Delete ${selectedItem.fileName}`}
                  className="inline-flex min-h-11 items-center gap-1.5 rounded-xl border border-white/30 px-3.5 text-xs font-semibold outline-none hover:bg-white/15 focus-visible:ring-2 focus-visible:ring-white"
                >
                  <Icon name="trash" />
                  Delete
                </button>
              )}

              <a
                href={selectedItem.downloadUrl}
                download={selectedItem.fileName}
                className="inline-flex min-h-11 items-center gap-1.5 rounded-xl bg-white/15 px-3.5 text-xs font-semibold outline-none hover:bg-white/25 focus-visible:ring-2 focus-visible:ring-white"
              >
                <Icon name="download" />
                Download
              </a>
            </div>
          </header>

          {canDeleteSelected && confirmDeleteKey === selectedItem.objectKey && (
            <div
              role="group"
              aria-label="Confirm deleting this photo"
              className="mx-4 flex shrink-0 flex-col gap-2 rounded-xl bg-surface px-4 py-3 text-sm text-foreground sm:mx-6 sm:flex-row sm:items-center sm:justify-between"
            >
              <p>Delete this photo for everyone on the trip?</p>
              <div className="flex gap-2">
                <Button
                  type="button"
                  variant="danger"
                  disabled={deletingKey === selectedItem.objectKey}
                  onClick={() => void deleteSelected()}
                >
                  {deletingKey === selectedItem.objectKey ? 'Deleting…' : 'Yes, delete'}
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  disabled={deletingKey === selectedItem.objectKey}
                  onClick={() => setConfirmDeleteKey(null)}
                >
                  Keep it
                </Button>
              </div>
            </div>
          )}

          {deleteError?.key === selectedItem.objectKey && (
            <p role="alert" className={noticeClass('danger', 'mx-4 mt-2 shrink-0 sm:mx-6')}>
              {deleteError.message}
            </p>
          )}

          <div
            className="relative flex min-h-0 flex-1 items-center justify-center px-12 py-3"
            style={{ touchAction: 'pan-y' }}
            onTouchStart={(event) => {
              swipeStartXRef.current = event.touches[0]?.clientX ?? null
            }}
            onTouchEnd={(event) => {
              const startX = swipeStartXRef.current
              const endX = event.changedTouches[0]?.clientX
              swipeStartXRef.current = null

              if (startX === null || endX === undefined || Math.abs(startX - endX) < 60) return

              moveViewer(endX < startX ? 1 : -1)
            }}
          >
            {isVideo(selectedItem) ? (
              <video src={selectedItem.previewUrl ?? selectedItem.viewUrl} controls playsInline className="max-h-full max-w-full rounded-xl" />
            ) : (
              // eslint-disable-next-line @next/next/no-img-element
              <img
                src={selectedItem.previewUrl ?? selectedItem.viewUrl}
                alt={selectedItem.fileName}
                draggable={false}
                className="max-h-full max-w-full rounded-xl object-contain"
              />
            )}

            {media.length > 1 && (
              <>
                <button
                  type="button"
                  onClick={() => moveViewer(-1)}
                  aria-label="Previous photo"
                  className={`${iconButton} absolute top-1/2 left-2 -translate-y-1/2 bg-white/15 sm:left-5`}
                >
                  <Icon name="chevronLeft" className="size-5" />
                </button>
                <button
                  type="button"
                  onClick={() => moveViewer(1)}
                  aria-label="Next photo"
                  className={`${iconButton} absolute top-1/2 right-2 -translate-y-1/2 bg-white/15 sm:right-5`}
                >
                  <Icon name="chevronRight" className="size-5" />
                </button>
              </>
            )}
          </div>

          <footer className="shrink-0 px-5 pb-4 text-center text-xs text-primary-foreground/80">
            {selectedItem.fileName}
            {selectedItem.uploadedAt && ` · ${formatUploadedAt(selectedItem.uploadedAt)}`}
            {media.length > 1 && <span className="mt-0.5 block">Use arrows or swipe to navigate</span>}
          </footer>
        </div>
      )}
    </main>
  )
}

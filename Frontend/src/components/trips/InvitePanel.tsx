'use client'

import { useId, useState } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { card, kicker, noticeClass } from '@/components/ui/styles'
import { describeInviteError, useGenerateInvite, useRevokeInvite, type InviteLink } from './useInvite'

const expiryFormat = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric' })

type Status = { kind: 'idle' } | { kind: 'copied' } | { kind: 'copyFailed' } | { kind: 'revoked' }

// US-004: the organizer creates, copies, revokes and replaces the shareable invite link.
export function InvitePanel({ tripId }: { tripId: string }) {
  const generate = useGenerateInvite(tripId)
  const revoke = useRevokeInvite(tripId)
  const [link, setLink] = useState<InviteLink | null>(null)
  const [status, setStatus] = useState<Status>({ kind: 'idle' })
  const inputId = useId()

  const error = generate.error ?? revoke.error
  const busy = generate.isPending || revoke.isPending

  function createLink() {
    revoke.reset()
    generate.mutate(undefined, {
      onSuccess: (created) => {
        setLink(created)
        setStatus({ kind: 'idle' })
      },
    })
  }

  function stopSharing() {
    generate.reset()
    revoke.mutate(undefined, {
      onSuccess: () => {
        setLink(null)
        setStatus({ kind: 'revoked' })
      },
    })
  }

  async function copyLink() {
    if (!link) return
    try {
      await navigator.clipboard.writeText(link.inviteUrl)
      setStatus({ kind: 'copied' })
    } catch {
      setStatus({ kind: 'copyFailed' })
    }
  }

  return (
    <section aria-labelledby="invite-heading" className={`${card} flex flex-col gap-4 p-5 sm:p-6`}>
      <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
        <div className="space-y-1">
          <span aria-hidden="true" className={kicker}>
            Invite
          </span>
          <h2 id="invite-heading" className="font-display text-2xl leading-tight font-bold tracking-tight">
            Invite your group
          </h2>
          <p className="text-sm text-muted-foreground">
            {link
              ? 'Share this link with friends to plan and split expenses together.'
              : status.kind === 'revoked'
                ? 'The link has been turned off. Nobody can join with it anymore.'
                : 'Create a link and send it to your group. They can join without any setup.'}
          </p>
        </div>
        {!link && (
          <Button type="button" onClick={createLink} disabled={busy} className="shrink-0 self-start">
            <Icon name="plus" />
            {generate.isPending ? 'Creating…' : 'Create invite link'}
          </Button>
        )}
      </div>

      {link && (
        <div className="flex flex-col gap-3">
          <div className="flex flex-col gap-1.5">
            <div className="flex min-w-0 overflow-hidden rounded-xl border border-input bg-surface shadow-xs focus-within:border-primary focus-within:ring-3 focus-within:ring-primary/20">
              <label htmlFor={inputId} className="flex shrink-0 items-center gap-1.5 border-r border-border bg-muted px-3 text-sm font-medium">
                <Icon name="link" className="size-4 text-muted-foreground" />
                Invite link
              </label>
              <input
                id={inputId}
                readOnly
                value={link.inviteUrl}
                aria-describedby={`${inputId}-hint`}
                onFocus={(event) => event.currentTarget.select()}
                className="min-h-11 min-w-0 flex-1 bg-transparent px-3 text-sm outline-none"
              />
              <button
                type="button"
                onClick={copyLink}
                disabled={busy}
                className="flex shrink-0 items-center gap-1.5 border-l border-border px-3 text-sm font-semibold text-primary hover:bg-primary-soft focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary disabled:opacity-50"
              >
                <Icon name="copy" />
                <span className="max-sm:sr-only">Copy link</span>
              </button>
            </div>
            <p id={`${inputId}-hint`} className="text-sm text-muted-foreground">
              Anyone with this link can join until {expiryFormat.format(new Date(link.expiresAt))}.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button type="button" variant="secondary" onClick={createLink} disabled={busy}>
              <Icon name="refresh" />
              Make a new link
            </Button>
            <Button type="button" variant="ghost" onClick={stopSharing} disabled={busy} className="text-danger hover:bg-danger-soft">
              Stop sharing
            </Button>
          </div>
        </div>
      )}

      <p role="status" className="text-sm font-medium text-success empty:hidden">
        {status.kind === 'copied' && 'Link copied.'}
        {status.kind === 'copyFailed' && 'We could not copy it. Select the link above and copy it by hand.'}
      </p>
      {error && (
        <p role="alert" className={noticeClass('danger')}>
          {describeInviteError(error)}
        </p>
      )}
    </section>
  )
}

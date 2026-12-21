'use client'

import { useEffect, useId, useRef, type ReactNode } from 'react'
import { Icon } from './Icon'

type Props = {
  open: boolean
  onClose: () => void
  title: string
  children: ReactNode
}

// Native <dialog>: focus trapping, Esc to close and backdrop come from the browser.
// Full-screen sheet on phones, centered card from the sm breakpoint up.
export function Modal({ open, onClose, title, children }: Props) {
  const ref = useRef<HTMLDialogElement>(null)
  // T-025: a unique id per modal, so two modals on one page never share "modal-title".
  const titleId = useId()

  useEffect(() => {
    const dialog = ref.current
    if (!dialog) return
    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()
  }, [open])

  return (
    <dialog
      ref={ref}
      onClose={onClose}
      aria-labelledby={titleId}
      className="m-0 mt-auto max-h-[92dvh] w-full max-w-none rounded-t-bubble border border-border bg-surface p-0 text-foreground shadow-2xl backdrop:bg-foreground/45 backdrop:backdrop-blur-xs sm:m-auto sm:max-w-lg sm:rounded-bubble"
    >
      <div className="flex items-center justify-between gap-3 border-b border-border px-5 py-3.5 sm:px-6">
        <h2 id={titleId} className="font-display text-xl font-bold tracking-tight">{title}</h2>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close"
          className="flex size-11 items-center justify-center rounded-full text-muted-foreground outline-none hover:bg-muted hover:text-foreground focus-visible:ring-2 focus-visible:ring-primary"
        >
          <Icon name="close" className="size-5" />
        </button>
      </div>
      <div className="px-5 py-5 sm:px-6">{children}</div>
    </dialog>
  )
}

import { useRef, useState } from 'react'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useFocusTrap } from './useFocusTrap'

function Viewer({ onEscape }: { onEscape?: () => void }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  useFocusTrap(ref, open, onEscape ?? (() => setOpen(false)))
  return (
    <>
      <button onClick={() => setOpen(true)}>Open photo</button>
      <button>Behind the viewer</button>
      {open && (
        <div ref={ref} role="dialog" aria-label="Photo viewer" tabIndex={-1}>
          <button onClick={() => setOpen(false)}>Close</button>
          <a href="#download">Download</a>
          <button>Next photo</button>
        </div>
      )}
    </>
  )
}

describe('useFocusTrap (T-025, WCAG 2.1.2 / 2.4.3)', () => {
  it('moves focus into the pop-up when it opens', async () => {
    render(<Viewer />)
    await userEvent.click(screen.getByRole('button', { name: 'Open photo' }))

    expect(screen.getByRole('button', { name: 'Close' })).toHaveFocus()
  })

  it('keeps Tab and Shift+Tab inside the pop-up', async () => {
    render(<Viewer />)
    await userEvent.click(screen.getByRole('button', { name: 'Open photo' }))

    await userEvent.tab()
    expect(screen.getByRole('link', { name: 'Download' })).toHaveFocus()
    await userEvent.tab()
    expect(screen.getByRole('button', { name: 'Next photo' })).toHaveFocus()
    await userEvent.tab()
    expect(screen.getByRole('button', { name: 'Close' })).toHaveFocus()
    await userEvent.tab({ shift: true })
    expect(screen.getByRole('button', { name: 'Next photo' })).toHaveFocus()
  })

  it('closes on Esc and puts focus back on what opened it', async () => {
    render(<Viewer />)
    const opener = screen.getByRole('button', { name: 'Open photo' })
    await userEvent.click(opener)

    await userEvent.keyboard('{Escape}')

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(opener).toHaveFocus()
  })

  it('returns focus after closing with the Close button too', async () => {
    render(<Viewer />)
    const opener = screen.getByRole('button', { name: 'Open photo' })
    await userEvent.click(opener)

    await userEvent.click(screen.getByRole('button', { name: 'Close' }))

    expect(opener).toHaveFocus()
  })
})

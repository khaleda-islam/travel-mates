import { render, screen } from '@testing-library/react'
import { TextField } from './TextField'

describe('TextField', () => {
  it('labels the input and marks optional fields', () => {
    render(<TextField label="Destination" />)
    expect(screen.getByLabelText(/Destination/)).toBeInTheDocument()
    expect(screen.getByText('(optional)')).toBeInTheDocument()
  })

  it('shows the error and flags the input as invalid', () => {
    render(<TextField label="Trip title" required error="Give your trip a name" />)
    const input = screen.getByLabelText('Trip title')
    expect(input).toHaveAttribute('aria-invalid', 'true')
    expect(input).toHaveAccessibleDescription('Give your trip a name')
  })
})

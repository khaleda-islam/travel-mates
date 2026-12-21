import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { api } from '@/lib/api'
import { CreateTripModal } from './CreateTripModal'

jest.mock('@/lib/api', () => ({ api: { get: jest.fn(), post: jest.fn() } }))

const push = jest.fn()
jest.mock('next/navigation', () => ({ useRouter: () => ({ push }) }))

const post = api.post as jest.Mock
const get = api.get as jest.Mock

const countries = [
  { id: 1, isoCode: 'CA', name: 'Canada' },
  { id: 2, isoCode: 'PT', name: 'Portugal' },
  { id: 3, isoCode: 'AQ', name: 'Antarctica' },
]
const citiesByCountry: Record<string, { id: number; name: string }[]> = {
  '1': [
    { id: 10, name: 'Calgary' },
    { id: 11, name: 'Toronto' },
  ],
  '2': [{ id: 20, name: 'Lisbon' }],
  '3': [],
}

function mockLocations() {
  get.mockImplementation(async (url: string) => {
    if (url === '/locations/countries') return { data: countries }
    const match = url.match(/^\/locations\/countries\/(\d+)\/cities$/)
    if (match) return { data: citiesByCountry[match[1]] ?? [] }
    throw new Error(`Unexpected GET ${url}`)
  })
}

// jsdom has no <dialog> modal support.
beforeAll(() => {
  HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
    this.setAttribute('open', '')
  }
  HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
    this.removeAttribute('open')
  }
})

beforeEach(() => {
  post.mockReset()
  push.mockReset()
  get.mockReset()
  mockLocations()
})

function renderModal(onClose = jest.fn()) {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <CreateTripModal open onClose={onClose} />
    </QueryClientProvider>,
  )
  return { onClose }
}

function badRequest(field: string, message: string) {
  return new AxiosError('Bad Request', '400', undefined, undefined, {
    status: 400,
    statusText: 'Bad Request',
    headers: {},
    config: { headers: new AxiosHeaders() },
    data: { status: 400, errors: [{ field, defaultMessage: message }] },
  })
}

describe('CreateTripModal', () => {
  it('requires only a trip name (FR-026)', async () => {
    renderModal()
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    expect(screen.getByLabelText('Trip name')).toHaveAccessibleDescription('Give your trip a name.')
    expect(screen.getByLabelText(/Country/)).not.toHaveAttribute('aria-invalid')
    expect(post).not.toHaveBeenCalled()
  })

  it('rejects an end date before the start date', async () => {
    renderModal()
    await userEvent.type(screen.getByLabelText('Trip name'), 'Cabin weekend')
    await userEvent.type(screen.getByLabelText(/Start date/), '2026-08-04')
    await userEvent.type(screen.getByLabelText(/End date/), '2026-08-02')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    expect(screen.getByLabelText(/End date/)).toHaveAccessibleDescription("The end date can't be before the start date.")
    expect(post).not.toHaveBeenCalled()
  })

  it('creates the trip and goes to its workspace (AC-006A)', async () => {
    post.mockResolvedValue({ data: { id: 'trip-42', name: 'Cabin weekend' } })
    const { onClose } = renderModal()

    await userEvent.type(screen.getByLabelText('Trip name'), '  Cabin weekend ')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    await waitFor(() => expect(push).toHaveBeenCalledWith('/trips/trip-42'))
    expect(post).toHaveBeenCalledWith('/trips', { name: 'Cabin weekend' })
    expect(onClose).toHaveBeenCalled()
  })

  it('has no free-text destination box, only country and city lists', async () => {
    renderModal()

    expect(screen.queryByRole('textbox', { name: /Destination/ })).not.toBeInTheDocument()
    expect(await screen.findByRole('option', { name: 'Canada' })).toBeInTheDocument()
    expect(screen.getByLabelText(/Country/)).toBeInstanceOf(HTMLSelectElement)
    expect(screen.getByLabelText(/City/)).toBeInstanceOf(HTMLSelectElement)
  })

  it('keeps City off until a country is chosen, then lists only that country\'s cities', async () => {
    renderModal()
    await screen.findByRole('option', { name: 'Canada' })

    expect(screen.getByLabelText(/City/)).toBeDisabled()

    await userEvent.selectOptions(screen.getByLabelText(/Country/), 'Canada')
    expect(await screen.findByRole('option', { name: 'Calgary' })).toBeInTheDocument()
    expect(screen.getByLabelText(/City/)).toBeEnabled()
    expect(screen.queryByRole('option', { name: 'Lisbon' })).not.toBeInTheDocument()
    expect(get).toHaveBeenCalledWith('/locations/countries/1/cities')
  })

  it('clears the city when the country changes', async () => {
    renderModal()
    await screen.findByRole('option', { name: 'Canada' })

    await userEvent.selectOptions(screen.getByLabelText(/Country/), 'Canada')
    await userEvent.selectOptions(await screen.findByLabelText(/City/), 'Toronto')
    expect(screen.getByLabelText(/City/)).toHaveValue('11')

    await userEvent.selectOptions(screen.getByLabelText(/Country/), 'Portugal')
    expect(screen.getByLabelText(/City/)).toHaveValue('')
  })

  it('says so when a country has no cities listed, and still allows saving', async () => {
    post.mockResolvedValue({ data: { id: 'trip-9' } })
    renderModal()
    await screen.findByRole('option', { name: 'Antarctica' })

    await userEvent.selectOptions(screen.getByLabelText(/Country/), 'Antarctica')

    expect(await screen.findByRole('option', { name: 'No cities listed for this country' })).toBeInTheDocument()
    expect(screen.getByLabelText(/City/)).toBeDisabled()

    await userEvent.type(screen.getByLabelText('Trip name'), 'Ice trip')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))
    await waitFor(() => expect(post).toHaveBeenCalledWith('/trips', { name: 'Ice trip', countryId: 3 }))
  })

  it('sends the chosen ids and optional fields only when filled in', async () => {
    post.mockResolvedValue({ data: { id: 'trip-7' } })
    renderModal()
    await screen.findByRole('option', { name: 'Portugal' })

    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon')
    await userEvent.selectOptions(screen.getByLabelText(/Country/), 'Portugal')
    await userEvent.selectOptions(await screen.findByLabelText(/City/), 'Lisbon')
    await userEvent.type(screen.getByLabelText(/Start date/), '2026-09-01')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    await waitFor(() =>
      expect(post).toHaveBeenCalledWith('/trips', {
        name: 'Lisbon',
        countryId: 2,
        cityId: 20,
        startDate: '2026-09-01',
      }),
    )
  })

  it('still lets the trip be created when the country list cannot load', async () => {
    get.mockRejectedValue(new AxiosError('Network Error', 'ERR_NETWORK'))
    post.mockResolvedValue({ data: { id: 'trip-3' } })
    renderModal()

    await userEvent.type(screen.getByLabelText('Trip name'), 'Cabin')
    expect(await screen.findByText(/add a destination later/)).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    await waitFor(() => expect(post).toHaveBeenCalledWith('/trips', { name: 'Cabin' }))
  })

  it("shows the backend's one-sentence location error", async () => {
    post.mockRejectedValue(
      new AxiosError('Bad Request', '400', undefined, undefined, {
        status: 400,
        statusText: 'Bad Request',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: { status: 400, message: "That city isn't in the country you chose." },
      }),
    )
    renderModal()

    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    expect(await screen.findByRole('alert')).toHaveTextContent("That city isn't in the country you chose.")
  })

  it('keeps what was typed and explains server validation errors', async () => {
    post.mockRejectedValue(badRequest('name', 'Trip name must be under 100 characters'))
    renderModal()

    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Some details need fixing')
    expect(screen.getByLabelText('Trip name')).toHaveValue('Lisbon')
    expect(screen.getByLabelText('Trip name')).toHaveAccessibleDescription('Trip name must be under 100 characters')
    expect(push).not.toHaveBeenCalled()
  })

  it("shows the backend's date-range error under the End date field", async () => {
    post.mockRejectedValue(badRequest('dateRangeValid', "The end date can't be before the start date"))
    renderModal()

    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    await screen.findByRole('alert')
    expect(screen.getByLabelText(/End date/)).toHaveAccessibleDescription("The end date can't be before the start date")
  })

  it('asks for a start date when only an end date is given', async () => {
    renderModal()
    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon')
    await userEvent.type(screen.getByLabelText(/End date/), '2026-09-05')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    expect(screen.getByLabelText(/Start date/)).toHaveAccessibleDescription('Add a start date too, or clear the end date.')
    expect(post).not.toHaveBeenCalled()
  })

  it('shows a plain-language message when the network fails', async () => {
    post.mockRejectedValue(new AxiosError('Network Error', 'ERR_NETWORK'))
    renderModal()

    await userEvent.type(screen.getByLabelText('Trip name'), 'Lisbon')
    await userEvent.click(screen.getByRole('button', { name: 'Create trip' }))

    expect(await screen.findByRole('alert')).toHaveTextContent("We couldn't reach Travel Mates")
    expect(screen.getByLabelText('Trip name')).toHaveValue('Lisbon')
  })
})

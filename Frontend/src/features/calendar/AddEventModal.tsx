'use client'

import { useId, useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { Modal } from '@/components/ui/Modal'
import { noticeClass } from '@/components/ui/styles'
import { fieldClass, TextField } from '@/components/ui/TextField'
import { easternToInstant } from './calendarTime'
import {
  describeEventError,
  dollarsToCents,
  LOCATION_MAX,
  newRequestId,
  TITLE_MAX,
  useCreateEvent,
  useCreateEventWithCost,
  useTripMembers,
  type CreateEventInput,
} from './useCalendar'

type Form = {
  title: string
  date: string
  startTime: string
  endTime: string
  location: string
  // US-014: optional cost, saved with the event in one request.
  logCost: boolean
  amount: string
  payerMemberId: string
}
type Errors = Partial<Record<'title' | 'date' | 'startTime' | 'endTime' | 'location' | 'amount' | 'payerMemberId', string>>

type TripDates = { startDate: string | null; endDate: string | null }

// Same rules as the backend (FR-013, FR-014), checked first so mistakes show instantly.
// Trip dates apply only when the trip has both a start and an end date.
export function validateEvent(form: Form, trip: TripDates): Errors {
  const errors: Errors = {}
  const title = form.title.trim()
  if (!title) errors.title = 'Give the event a title.'
  else if (title.length > TITLE_MAX) errors.title = `Keep the title under ${TITLE_MAX} characters.`
  if (form.location.trim().length > LOCATION_MAX) errors.location = `Keep the location under ${LOCATION_MAX} characters.`

  if (!form.date) errors.date = 'Pick the day of the event.'
  else if (trip.startDate && trip.endDate && (form.date < trip.startDate || form.date > trip.endDate)) {
    errors.date = `Pick a day within the trip (${trip.startDate} to ${trip.endDate}).`
  }
  if (!form.startTime) errors.startTime = 'Add a start time.'
  if (!form.endTime) errors.endTime = 'Add an end time.'
  if (form.startTime && form.endTime && form.endTime <= form.startTime) {
    errors.endTime = 'The event must end after it starts.'
  }
  if (form.logCost) {
    const cents = dollarsToCents(form.amount)
    if (!form.amount.trim()) errors.amount = 'Enter the total cost.'
    else if (cents === null) errors.amount = 'Enter the cost in dollars, like 45 or 45.50.'
    else if (cents <= 0) errors.amount = 'The cost must be more than $0.'
    if (!form.payerMemberId) errors.payerMemberId = 'Pick who paid.'
  }
  return errors
}

function toRequest(form: Form): CreateEventInput {
  const request: CreateEventInput = {
    title: form.title.trim(),
    startAt: easternToInstant(form.date, form.startTime).toISOString(),
    endAt: easternToInstant(form.date, form.endTime).toISOString(),
  }
  if (form.location.trim()) request.location = form.location.trim()
  return request
}

export function AddEventModal({
  open,
  onClose,
  tripId,
  trip,
}: {
  open: boolean
  onClose: () => void
  tripId: string
  trip: TripDates
}) {
  const createEvent = useCreateEvent(tripId)
  const createWithCost = useCreateEventWithCost(tripId)
  const saving = createEvent.isPending || createWithCost.isPending
  const emptyForm: Form = {
    title: '', date: trip.startDate ?? '', startTime: '', endTime: '', location: '',
    logCost: false, amount: '', payerMemberId: '',
  }
  const [form, setForm] = useState<Form>(emptyForm)
  const [errors, setErrors] = useState<Errors>({})
  const [formError, setFormError] = useState<string | null>(null)
  // One id per filled-in form: a retry after a dropped connection can never save the cost twice.
  const [requestId] = useState(newRequestId)
  const members = useTripMembers(tripId, form.logCost)

  const update = (field: keyof Errors) => (value: string) => {
    setForm((current) => ({ ...current, [field]: value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  function close() {
    if (saving) return
    setForm(emptyForm)
    setErrors({})
    setFormError(null)
    onClose()
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const found = validateEvent(form, trip)
    setErrors(found)
    setFormError(null)
    if (Object.keys(found).length > 0) return

    const callbacks = {
      onSuccess: () => {
        setForm(emptyForm)
        onClose()
      },
      // Keep everything the user typed so they can fix it and retry.
      onError: (error: unknown) => setFormError(describeEventError(error)),
    }

    if (!form.logCost) {
      createEvent.mutate(toRequest(form), callbacks)
      return
    }
    createWithCost.mutate(
      {
        ...toRequest(form),
        description: form.title.trim(),
        amountCents: dollarsToCents(form.amount)!,
        expenseDate: form.date,
        payerMemberId: form.payerMemberId,
        idempotencyKey: requestId,
      },
      callbacks,
    )
  }

  const memberCount = members.data?.length ?? 0

  return (
    <Modal open={open} onClose={close} title="Add event">
      <form noValidate onSubmit={handleSubmit} className="flex flex-col gap-4">
        <p className="text-sm text-muted-foreground">Times are in Eastern time.</p>

        {formError && (
          <p role="alert" className={noticeClass('danger', 'font-semibold')}>
            {formError}
          </p>
        )}

        <TextField
          label="Title"
          required
          autoComplete="off"
          placeholder="Dinner at the harbour"
          maxLength={TITLE_MAX}
          value={form.title}
          onChange={(e) => update('title')(e.target.value)}
          error={errors.title}
        />
        <TextField
          label="Date"
          type="date"
          required
          min={trip.startDate && trip.endDate ? trip.startDate : undefined}
          max={trip.startDate && trip.endDate ? trip.endDate : undefined}
          value={form.date}
          onChange={(e) => update('date')(e.target.value)}
          error={errors.date}
          hint={trip.startDate && trip.endDate ? 'Pick a day within your trip.' : undefined}
        />
        <div className="grid grid-cols-2 gap-3">
          <TextField
            label="Start time"
            type="time"
            required
            value={form.startTime}
            onChange={(e) => update('startTime')(e.target.value)}
            error={errors.startTime}
          />
          <TextField
            label="End time"
            type="time"
            required
            value={form.endTime}
            onChange={(e) => update('endTime')(e.target.value)}
            error={errors.endTime}
          />
        </div>
        <TextField
          label="Location"
          autoComplete="off"
          placeholder="Old Port"
          maxLength={LOCATION_MAX}
          value={form.location}
          onChange={(e) => update('location')(e.target.value)}
          error={errors.location}
        />

        {/* US-014 AC 1-2: optional toggle that reveals the cost fields. */}
        <label className="flex min-h-11 cursor-pointer items-center gap-3 rounded-xl border border-border bg-muted/60 px-4 py-3">
          <input
            type="checkbox"
            className="size-5 accent-primary"
            checked={form.logCost}
            onChange={(e) => {
              const checked = e.target.checked
              setForm((current) => ({ ...current, logCost: checked }))
              setErrors((current) => ({ ...current, amount: undefined, payerMemberId: undefined }))
            }}
          />
          <Icon name="dollar" className="size-4 text-muted-foreground" />
          <span className="font-medium">Log cost to budget</span>
        </label>

        {form.logCost && (
          <fieldset className="flex flex-col gap-4 rounded-xl border border-border p-4">
            <legend className="px-1 text-sm font-semibold">Shared cost</legend>
            <TextField
              label="Total cost ($)"
              required
              inputMode="decimal"
              autoComplete="off"
              placeholder="45.00"
              value={form.amount}
              onChange={(e) => update('amount')(e.target.value)}
              error={errors.amount}
            />
            <PayerSelect
              value={form.payerMemberId}
              onChange={update('payerMemberId')}
              error={errors.payerMemberId}
              members={members.data ?? []}
              loading={members.isPending}
              failed={members.isError}
            />
            <p className="text-sm text-muted-foreground">
              {memberCount > 0
                ? `Split equally between all ${memberCount} ${memberCount === 1 ? 'member' : 'members'}.`
                : 'Split equally between all trip members.'}
            </p>
          </fieldset>
        )}

        <Button type="submit" disabled={saving} className="mt-1 min-h-12 w-full text-base">
          {saving ? 'Adding event…' : 'Add event'}
        </Button>
      </form>
    </Modal>
  )
}

function PayerSelect({
  value,
  onChange,
  error,
  members,
  loading,
  failed,
}: {
  value: string
  onChange: (value: string) => void
  error?: string
  members: { id: string; name: string }[]
  loading: boolean
  failed: boolean
}) {
  const id = useId()
  const describedBy = error ? `${id}-error` : failed ? `${id}-hint` : undefined
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-medium">
        Paid by
      </label>
      <select
        id={id}
        required
        disabled={loading || failed}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={`${fieldClass} ${error ? 'border-danger' : 'border-input'}`}
      >
        <option value="">{loading ? 'Loading members…' : 'Choose who paid'}</option>
        {members.map((member) => (
          <option key={member.id} value={member.id}>
            {member.name}
          </option>
        ))}
      </select>
      {error ? (
        <p id={`${id}-error`} className="text-sm text-danger">{error}</p>
      ) : failed ? (
        <p id={`${id}-hint`} className="text-sm text-danger">We couldn&apos;t load the trip members. Close this and try again.</p>
      ) : null}
    </div>
  )
}

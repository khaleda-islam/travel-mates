'use client'

import { isAxiosError } from 'axios'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { SelectField } from '@/components/ui/SelectField'
import { noticeClass } from '@/components/ui/styles'
import { fieldClass, TextField } from '@/components/ui/TextField'
import { useFocusTrap } from '@/components/ui/useFocusTrap'
import { newRequestId } from '@/features/calendar/useCalendar'
import { parseCents, planCustomSplit, planEqualSplit, type SplitMember } from '@/lib/expense-splits'
import { createExpense, formatMoney } from './expenses'

type Form = { description: string; amount: string; expenseDate: string; payerMemberId: string }
type Errors = Partial<Record<keyof Form, string>>

function todayYMD() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const DESCRIPTION_MAX = 255

function describeCreateError(error: unknown) {
  if (isAxiosError(error)) {
    const status = error.response?.status
    const message = error.response?.data?.message
    // The backend explains rejected expenses in plain sentences.
    if (status === 400 && typeof message === 'string' && message) return message
    if (status === 403) return 'Only members of this trip can add expenses.'
    if (status === 404) return 'The person who paid is no longer on this trip. Refresh and pick someone else.'
    if (!error.response) return "We couldn't reach Travel Mates. Check your connection and try again. Your details are still here."
  }
  return 'Something went wrong on our side. Your details are still here, so try again in a moment.'
}

// US-008 / US-009: add a shared cost, split equally among the people ticked or by exact amounts.
export function ExpenseModal({
  open,
  onClose,
  members,
  tripId,
  onCreated,
}: {
  open: boolean
  onClose: () => void
  members: SplitMember[]
  tripId: string
  onCreated: () => void
}) {
  const emptyForm = (): Form => ({ description: '', amount: '', expenseDate: todayYMD(), payerMemberId: '' })
  const [form, setForm] = useState<Form>(emptyForm)
  const [errors, setErrors] = useState<Errors>({})
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  // One key per filled-in form: a retry after a dropped connection can never save the expense twice.
  const [requestId, setRequestId] = useState(newRequestId)

  // US-009: "equal" splits among the people ticked, "custom" takes an exact amount per person.
  const [splitMode, setSplitMode] = useState<'equal' | 'custom'>('equal')
  const [excludedIds, setExcludedIds] = useState<string[]>([])
  const [customAmounts, setCustomAmounts] = useState<Record<string, string>>({})

  function reset() {
    setForm(emptyForm())
    setErrors({})
    setError(null)
    setSplitMode('equal')
    setExcludedIds([])
    setCustomAmounts({})
    setRequestId(newRequestId())
  }

  function close() {
    if (submitting) return
    reset()
    onClose()
  }

  // Esc closes, except while saving.
  useEffect(() => {
    if (!open) return
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !submitting) {
        reset()
        onClose()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, submitting, onClose])

  // T-025: keep keyboard focus inside the dialog and return it to "Add expense" afterwards.
  const dialogRef = useRef<HTMLDivElement>(null)
  useFocusTrap(dialogRef, open)

  if (!open) return null

  // Until someone is picked, the first member is the payer (members can arrive after the form opens).
  const payerMemberId = form.payerMemberId || members[0]?.id || ''

  const update = (field: keyof Form) => (value: string) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    setErrors((prev) => ({ ...prev, [field]: undefined }))
    setError(null)
  }

  // The split is checked as the amounts change, so the message under the list is always current.
  const parsed = parseCents(form.amount)
  const amountCents = parsed !== null && parsed > 0 ? parsed : null
  const plan =
    amountCents == null
      ? null
      : splitMode === 'equal'
        ? planEqualSplit(amountCents, members, excludedIds, payerMemberId)
        : planCustomSplit(amountCents, members, customAmounts, formatMoney)
  const sharesByMember = new Map((plan?.ok ? plan.shares : []).map((s) => [s.memberId, s.shareCents]))

  function validate(): Errors {
    const found: Errors = {}
    const description = form.description.trim()
    if (!description) found.description = 'Add a short description, like Groceries.'
    else if (description.length > DESCRIPTION_MAX) found.description = `Keep the description under ${DESCRIPTION_MAX} characters.`
    if (!form.amount.trim()) found.amount = 'Enter the total amount.'
    else if (parsed === null) found.amount = 'Enter the amount in dollars, like 45 or 45.50.'
    else if (parsed <= 0) found.amount = 'The amount must be more than $0.'
    if (!form.expenseDate) found.expenseDate = 'Pick the day it was paid.'
    if (!payerMemberId) found.payerMemberId = 'Pick who paid.'
    return found
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (submitting) return
    const found = validate()
    setErrors(found)
    setError(null)
    if (Object.keys(found).length > 0 || amountCents == null || !plan) return
    if (!plan.ok) {
      setError(plan.message)
      return
    }
    setSubmitting(true)
    try {
      await createExpense(tripId, {
        description: form.description.trim(),
        amountCents,
        expenseDate: form.expenseDate,
        payerMemberId,
        idempotencyKey: requestId,
        ...plan.payload,
      })
      reset()
      onClose()
      onCreated()
    } catch (err) {
      // Keep everything typed (and the same request id) so a retry is safe.
      setError(describeCreateError(err))
    } finally {
      setSubmitting(false)
    }
  }

  let splitStatus: string | null = null
  if (splitMode === 'custom' && amountCents == null) splitStatus = 'Enter the amount above to assign shares.'
  else if (plan && !plan.ok) splitStatus = plan.message
  else if (splitMode === 'custom' && amountCents != null) splitStatus = `All ${formatMoney(amountCents)} is assigned.`

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-foreground/45 backdrop-blur-xs sm:items-center sm:px-4"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) close()
      }}
    >
      <div
        ref={dialogRef}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby="add-expense-title"
        className="max-h-[92dvh] w-full overflow-y-auto rounded-t-bubble border border-border bg-surface shadow-2xl outline-none sm:max-w-lg sm:rounded-bubble"
      >
        <div className="flex items-start justify-between gap-3 border-b border-border px-5 py-3.5 sm:px-6">
          <div>
            <h2 id="add-expense-title" className="font-display text-xl font-bold tracking-tight">
              Add expense
            </h2>
            <p className="text-sm text-muted-foreground">Split it equally or enter who owes what.</p>
          </div>
          <button
            type="button"
            onClick={close}
            aria-label="Close"
            className="flex size-11 shrink-0 items-center justify-center rounded-full text-muted-foreground hover:bg-muted hover:text-foreground focus-visible:outline-2 focus-visible:outline-primary"
          >
            <Icon name="close" className="size-5" />
          </button>
        </div>

        <form noValidate onSubmit={submit} className="flex flex-col gap-4 px-5 py-5 sm:px-6">
          <TextField
            id="expense-description"
            label="Description"
            required
            autoComplete="off"
            maxLength={DESCRIPTION_MAX}
            placeholder="e.g., Groceries"
            value={form.description}
            onChange={(e) => update('description')(e.target.value)}
            error={errors.description}
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <TextField
              id="expense-amount"
              label="Amount"
              required
              inputMode="decimal"
              autoComplete="off"
              placeholder="0.00"
              value={form.amount}
              onChange={(e) => update('amount')(e.target.value)}
              error={errors.amount}
            />
            <TextField
              id="expense-date"
              label="Date"
              type="date"
              required
              value={form.expenseDate}
              onChange={(e) => update('expenseDate')(e.target.value)}
              error={errors.expenseDate}
            />
          </div>

          <SelectField
            id="expense-payer"
            label="Paid by"
            required
            value={payerMemberId}
            onChange={(e) => update('payerMemberId')(e.target.value)}
            error={errors.payerMemberId}
          >
            {members.map((m) => (
              <option key={m.id} value={m.id}>
                {m.name}
              </option>
            ))}
          </SelectField>

          <fieldset className="flex flex-col gap-2">
            <legend className="mb-1 text-sm font-medium">How to split it</legend>

            <div className="grid grid-cols-2 gap-1 rounded-xl bg-muted p-1">
              {(
                [
                  ['equal', 'Split equally'],
                  ['custom', 'Custom amounts'],
                ] as const
              ).map(([mode, label]) => (
                <label
                  key={mode}
                  className={`flex min-h-11 cursor-pointer items-center justify-center gap-2 rounded-lg px-2 text-sm font-semibold transition-colors has-focus-visible:outline-2 has-focus-visible:outline-primary ${
                    splitMode === mode ? 'bg-surface text-foreground shadow-sm' : 'text-muted-foreground hover:text-foreground'
                  }`}
                >
                  <input
                    type="radio"
                    name="expense-split-mode"
                    className="sr-only"
                    checked={splitMode === mode}
                    onChange={() => setSplitMode(mode)}
                  />
                  {label}
                </label>
              ))}
            </div>

            <ul className="flex max-h-56 flex-col divide-y divide-border overflow-auto rounded-xl border border-border">
              {splitMode === 'equal'
                ? members.map((m) => {
                    const included = !excludedIds.includes(m.id)
                    const share = sharesByMember.get(m.id)
                    return (
                      <li key={m.id} className="flex items-center justify-between gap-3 px-3 text-sm">
                        <label className="flex min-h-11 flex-1 cursor-pointer items-center gap-3">
                          <input
                            type="checkbox"
                            className="size-4.5 accent-primary"
                            checked={included}
                            onChange={() =>
                              setExcludedIds((prev) => (included ? [...prev, m.id] : prev.filter((id) => id !== m.id)))
                            }
                          />
                          {m.name}
                        </label>
                        {included && share !== undefined && (
                          <span className="font-medium tabular-nums text-muted-foreground">{formatMoney(share)}</span>
                        )}
                      </li>
                    )
                  })
                : members.map((m) => (
                    <li key={m.id} className="flex items-center justify-between gap-3 px-3 py-1.5 text-sm">
                      <label htmlFor={`split-amount-${m.id}`} className="flex-1">
                        {m.name}
                      </label>
                      <input
                        id={`split-amount-${m.id}`}
                        className={`${fieldClass} w-32 border-input text-right tabular-nums`}
                        inputMode="decimal"
                        placeholder="0.00"
                        value={customAmounts[m.id] ?? ''}
                        onChange={(e) => setCustomAmounts((prev) => ({ ...prev, [m.id]: e.target.value }))}
                      />
                    </li>
                  ))}
            </ul>

            {splitMode === 'custom' && (
              <p className="text-xs text-muted-foreground">Leave a box empty for anyone who doesn&apos;t owe anything.</p>
            )}

            <p role="status" className={`min-h-5 text-sm ${plan && !plan.ok ? 'font-medium text-danger' : 'text-muted-foreground'}`}>
              {splitStatus}
            </p>
          </fieldset>

          {error && (
            <p role="alert" className={noticeClass('danger')}>
              {error}
            </p>
          )}

          <Button type="submit" disabled={submitting || (plan !== null && !plan.ok)} className="min-h-12 w-full text-base">
            {submitting ? 'Adding…' : 'Add expense'}
          </Button>
        </form>
      </div>
    </div>
  )
}

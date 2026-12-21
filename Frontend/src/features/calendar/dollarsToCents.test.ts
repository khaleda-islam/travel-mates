import { dollarsToCents } from './useCalendar'

describe('dollarsToCents (integer-cents money)', () => {
  it.each([
    ['45', 4500],
    ['45.5', 4550],
    ['45.50', 4550],
    ['0.07', 7],
    [' 12.30 ', 1230],
    ['0', 0],
  ])('turns %p into %p cents', (text, cents) => {
    expect(dollarsToCents(text)).toBe(cents)
  })

  it.each(['', 'abc', '12.345', '-5', '1,000', '$5', '.5'])('rejects %p', (text) => {
    expect(dollarsToCents(text)).toBeNull()
  })
})

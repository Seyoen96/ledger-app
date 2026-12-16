import { describe, expect, it } from 'vitest'
import { formatMoney, isValidAmount } from './money'

describe('formatMoney', () => {
  it('shows at least two decimals', () => {
    expect(formatMoney('70')).toBe('70.00')
    expect(formatMoney('70.5')).toBe('70.50')
  })

  it('trims trailing zeros beyond two decimals', () => {
    expect(formatMoney('70.0000')).toBe('70.00')
  })

  it('keeps significant decimals up to four', () => {
    expect(formatMoney('1.2345')).toBe('1.2345')
  })

  it('groups thousands', () => {
    expect(formatMoney('1234567.8900')).toBe('1 234 567.89')
  })

  it('does not lose precision on values a floating-point number cannot hold', () => {
    expect(formatMoney('9007199254740993.0100')).toBe('9 007 199 254 740 993.01')
  })
})

describe('isValidAmount', () => {
  it('accepts positive decimals with up to four fraction digits', () => {
    for (const value of ['1', '0.01', '10.5', '123.4567']) {
      expect(isValidAmount(value)).toBe(true)
    }
  })

  it('rejects zero, negatives, too many decimals, and non-numbers', () => {
    for (const value of ['0', '0.0', '-1', '1.23456', 'abc', '', '1,5', '1e3', ' 1']) {
      expect(isValidAmount(value)).toBe(false)
    }
  })
})
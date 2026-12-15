// Amounts stay strings end to end; they are never converted to floating-point numbers.

export function formatMoney(value: string): string {
  const [integer, fraction = ''] = value.split('.')
  const decimals = fraction.replace(/0+$/, '').padEnd(2, '0')
  const grouped = integer.replace(/\B(?=(\d{3})+(?!\d))/g, ' ')
  return `${grouped}.${decimals}`
}

// Positive decimal with at most four fraction digits, matching the backend column
export function isValidAmount(value: string): boolean {
  return /^\d{1,15}(\.\d{1,4})?$/.test(value) && /[1-9]/.test(value)
}
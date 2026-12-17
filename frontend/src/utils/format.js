const integer = new Intl.NumberFormat('en-IN')
export function money(text) {
  const [whole, fraction = ''] = text.split('.')
  return '₹' + integer.format(BigInt(whole)) + '.' + fraction.padEnd(2, '0')
}

export function amountError(value, allowZero = false) {
  if (!/^\d{1,17}(\.\d{1,2})?$/.test(value)) return 'Enter up to 17 digits and two decimal places.'
  if (!allowZero && !/[1-9]/.test(value)) return 'Enter an amount greater than zero.'
  return ''
}

export function dateLabel(value, time = false) {
  return new Date(value).toLocaleString('en-IN', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    ...(time && { hour: 'numeric', minute: '2-digit' }),
  })
}

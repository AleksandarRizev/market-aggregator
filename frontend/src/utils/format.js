const MONTHS_SHORT = ['јан', 'фев', 'мар', 'апр', 'мај', 'јун', 'јул', 'авг', 'сеп', 'окт', 'ное', 'дек']

export function plural(count, one, many) {
  const n = Math.abs(Math.trunc(Number(count)))
  return n % 10 === 1 && n % 100 !== 11 ? one : many
}

function groupNumber(value, fractionDigits) {
  const fixed = Math.abs(value).toFixed(fractionDigits)
  const [integer, fraction] = fixed.split('.')
  const grouped = integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.')
  return `${value < 0 ? '-' : ''}${grouped}${fraction ? `,${fraction}` : ''}`
}

export function formatNumber(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '-'
  const n = Number(value)
  if (Number.isInteger(n)) return groupNumber(n, 0)
  return groupNumber(n, 2).replace(/,?0+$/, '')
}

export function formatPrice(value, { suffix = true } = {}) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '-'
  const n = Number(value)
  const text = groupNumber(n, Number.isInteger(n) ? 0 : 2)
  return suffix ? `${text} ден.` : text
}

export function formatDate(value) {
  if (!value) return '-'
  const d = new Date(value)
  return `${d.getDate()} ${MONTHS_SHORT[d.getMonth()]} ${d.getFullYear()}`
}

export function formatShortDate(value) {
  if (!value) return '-'
  const d = new Date(value)
  return `${d.getDate()} ${MONTHS_SHORT[d.getMonth()]}`
}

export function formatDateTime(value) {
  if (!value) return '-'
  const d = new Date(value)
  const hh = String(d.getHours()).padStart(2, '0')
  const mm = String(d.getMinutes()).padStart(2, '0')
  return `${formatShortDate(d)}, ${hh}:${mm}`
}

export function formatRelative(value) {
  if (!value) return '-'
  const seconds = Math.round((Date.now() - new Date(value).getTime()) / 1000)
  if (seconds < 0) return formatDateTime(value)
  if (seconds < 60) return 'штотуку'
  const minutes = Math.round(seconds / 60)
  if (minutes < 60) return `пред ${minutes} ${plural(minutes, 'минута', 'минути')}`
  const hours = Math.round(minutes / 60)
  if (hours < 24) return `пред ${hours} ${plural(hours, 'час', 'часа')}`
  const days = Math.round(hours / 24)
  if (days === 1) return 'вчера'
  if (days < 30) return `пред ${days} ${plural(days, 'ден', 'дена')}`
  return formatDate(value)
}

export function formatDuration(ms) {
  if (ms === null || ms === undefined) return '-'
  const seconds = Math.round(ms / 1000)
  if (seconds < 60) return `${seconds} с`
  const minutes = Math.floor(seconds / 60)
  return `${minutes} мин ${seconds % 60} с`
}

export function countLabel(count, one, many) {
  return `${formatNumber(count)} ${plural(count, one, many)}`
}

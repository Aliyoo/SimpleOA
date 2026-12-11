const DATE_ONLY_PATTERN = /^(\d{4})-(\d{2})-(\d{2})$/

export const getDateOnlyParts = (value) => {
  if (typeof value !== 'string') return null
  const matched = value.match(DATE_ONLY_PATTERN)
  if (!matched) return null

  const year = Number(matched[1])
  const month = Number(matched[2])
  const day = Number(matched[3])
  const localDate = new Date(year, month - 1, day)
  if (
    localDate.getFullYear() !== year ||
    localDate.getMonth() !== month - 1 ||
    localDate.getDate() !== day
  ) {
    return null
  }
  return { year, month, day }
}

export const formatDateOnly = (value, separator = '/') => {
  const parts = getDateOnlyParts(value)
  if (!parts) return null
  return `${parts.year}${separator}${String(parts.month).padStart(2, '0')}${separator}${String(parts.day).padStart(2, '0')}`
}

export const getDateOnlyWeekday = (value) => {
  const parts = getDateOnlyParts(value)
  if (!parts) return null
  return new Date(parts.year, parts.month - 1, parts.day).getDay()
}

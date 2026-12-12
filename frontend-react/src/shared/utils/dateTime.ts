export function localDateTimeToIso(value: string | null | undefined): string | null {
  if (!value?.trim()) return null
  const parsed = new Date(value)
  return Number.isNaN(parsed.getTime()) ? null : parsed.toISOString()
}

export function splitLocalDateTime(value: string | null | undefined) {
  const [date = '', time = ''] = value?.split('T') ?? []
  return { date, time: time.slice(0, 5) }
}

export function combineLocalDateTime(date: string, time: string) {
  return date ? `${date}T${time || '00:00'}` : ''
}

/** The `datetime-local` input value (`YYYY-MM-DDTHH:mm`, local time) of a date; empty when missing or invalid. */
export function toDatetimeLocal(date: Date | string | null | undefined): string {
  if (!date) return ''
  const converted = new Date(date)
  if (isNaN(converted.getTime())) return ''
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${converted.getFullYear()}-${pad(converted.getMonth() + 1)}-${pad(converted.getDate())}T${pad(converted.getHours())}:${pad(converted.getMinutes())}`
}

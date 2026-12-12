/**
 * Date utility functions. Without an explicit locale they follow the app
 * language (`currentLocale`).
 */

import { currentLocale } from './locale'

/**
 * Format a date to a localized string
 */
export function formatDate(
  date: Date | string | number,
  options?: Intl.DateTimeFormatOptions,
  locale: string = currentLocale()
): string {
  const d = new Date(date)
  return d.toLocaleDateString(locale, options ?? {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  })
}

/**
 * Format a date as the admin tables show it: day, short month and year ("Nov 13, 2026", "13 nov 2026").
 */
export function formatShortDate(
  date: Date | string | number,
  locale: string = currentLocale()
): string {
  return formatDate(date, { year: 'numeric', month: 'short', day: 'numeric' }, locale)
}

/**
 * Format a date with time
 */
export function formatDateTime(
  date: Date | string | number,
  locale: string = currentLocale()
): string {
  const d = new Date(date)
  return d.toLocaleString(locale, {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  })
}

/**
 * Format time only
 */
export function formatTime(
  date: Date | string | number,
  locale: string = currentLocale()
): string {
  const d = new Date(date)
  return d.toLocaleTimeString(locale, {
    hour: '2-digit',
    minute: '2-digit',
  })
}

/**
 * Format an event start: short weekday, day, short month and time
 */
export function formatEventDate(
  date: Date | string | number,
  locale: string = currentLocale()
): string {
  return new Date(date).toLocaleString(locale, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  })
}

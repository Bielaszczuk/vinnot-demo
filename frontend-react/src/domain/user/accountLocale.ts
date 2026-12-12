/** Language stored on the account; notifications are rendered in it. */
export type PreferredLanguage = 'es' | 'en'

/** True when the account already stores this interface language and browser time zone. */
export function accountLocaleUpToDate(
  stored: { preferredLanguage?: string | null; timezone?: string | null },
  uiLanguage: string,
  deviceTimezone: string | undefined,
): boolean {
  return stored.preferredLanguage === toPreferredLanguage(uiLanguage) && (!deviceTimezone || stored.timezone === deviceTimezone)
}

/** Maps an interface locale such as "en-US" to the account language the backend stores. */
export function toPreferredLanguage(uiLanguage: string | null | undefined): PreferredLanguage {
  return uiLanguage?.trim().toLowerCase().startsWith('en') ? 'en' : 'es'
}

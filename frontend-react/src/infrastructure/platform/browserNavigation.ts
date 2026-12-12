/** Browser navigation the application layer asks for, kept out of components and services. */
export const browserNavigation = {
  /** Leaves the app for an external page in the same tab, e.g. an OAuth authorize URL that redirects back. */
  leaveTo(url: string): void {
    window.location.assign(url)
  },
  /**
   * Opens an external page (maps, a contact link) in a new tab that cannot reach back into the app. Browsers only
   * allow it inside the user's click, so callers must not await anything before it.
   */
  openInNewTab(url: string): void {
    window.open(url, '_blank', 'noopener,noreferrer')
  },
}

import { browserNavigation } from '@infrastructure/platform/browserNavigation'

/** External pages the screens open (maps, directions, contact links), kept behind the browser adapter. */
export const externalLinksService = {
  /** Opens the link in a new tab without opener access; call it synchronously from the click. Null opens nothing. */
  openInNewTab(url: string | null): void {
    if (url) browserNavigation.openInNewTab(url)
  },
}

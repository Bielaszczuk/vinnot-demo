import { env } from '@app/env'

export const sharingGateway = {
  /** Public web origin that canonical share links point to for this deployment. */
  publicOrigin: () => (env.appEnv === 'production' ? 'https://vinnot.com' : 'https://dev.vinnot.com'),
  canShare: () => typeof navigator.share === 'function',
  share: (data: ShareData) => navigator.share(data),
  async copy(text: string): Promise<void> {
    if (!navigator.clipboard?.writeText) throw new Error('Clipboard unavailable')
    await navigator.clipboard.writeText(text)
  },
}

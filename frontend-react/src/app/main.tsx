import { createRoot } from 'react-dom/client'
import { App } from './App'
import { i18nReady } from '@i18n/index'
import { installStaleBundleReload } from '@infrastructure/platform/staleBundleReload'

import '@assets/styles/tailwind.css'
import '@assets/styles/globals.css'

/**
 * Application entrypoint.
 *
 * Conditionally starts MSW for mock API in development, waits for the
 * active language file, then mounts the React tree. A tab left open across a
 * deploy reloads once when a chunk of the previous build is gone.
 */
async function bootstrap() {
  installStaleBundleReload()

  // Start MSW if mock mode is enabled
  if (import.meta.env.DEV && import.meta.env.VITE_MOCK_API === 'true') {
    const { worker } = await import('@mocks/browser')
    await worker.start({
      onUnhandledRequest: 'bypass',
      serviceWorker: {
        url: '/mockServiceWorker.js',
      },
    })
    console.log('[MSW] Mock service worker started')
  }

  await i18nReady

  const root = document.getElementById('root')
  if (!root) throw new Error('Root element not found')

  createRoot(root).render(<App />)
}

bootstrap()

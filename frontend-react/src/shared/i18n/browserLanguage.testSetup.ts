/**
 * Vitest setup: jsdom reports an en-US browser, while the suite is written for the product default, a Spanish
 * (Argentina) browser. Tests that need another browser language override this getter with `vi.spyOn`.
 */
Object.defineProperty(window.navigator, 'languages', { configurable: true, get: () => ['es-AR'] })

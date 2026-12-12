// Only the originating event screen may be resumed. No callback credentials enter routing state.
let target = '/partner/events';
// A failed account link waits here until the screen that started it listens.
let pendingLinkFailure = false;
const linkFailureListeners = new Set<() => void>();

export const paymentReturnNavigation = {
  remember(path: string) {
    target = path === '/admin/events' ? path : '/partner/events';
    // A new attempt makes an older, unreported failure irrelevant.
    pendingLinkFailure = false;
  },
  destination() { return target; },
  /** The Mercado Pago account link came back with `result=error`. */
  linkFailed() {
    if (linkFailureListeners.size === 0) {
      pendingLinkFailure = true;
      return;
    }
    linkFailureListeners.forEach((listener) => listener());
  },
  /** Hears failed links; a failure that arrived before anyone listened is delivered at once. */
  onLinkFailure(listener: () => void) {
    linkFailureListeners.add(listener);
    if (pendingLinkFailure) {
      pendingLinkFailure = false;
      listener();
    }
    return () => { linkFailureListeners.delete(listener); };
  },
};

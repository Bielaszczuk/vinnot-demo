/**
 * A native `Modal` covers the root toast host, so a toast shown while one is open would
 * draw beneath it. A modal shell renders `ModalToastOutlet` inside itself: while it is
 * mounted, the nearest `ToastProvider` draws its toasts there instead of at the root. With
 * several outlets open, the last one mounted (the top modal) draws them.
 */
import { createContext, useContext, useEffect, useRef, type ReactNode } from "react";

export interface ToastOutletContextValue {
  /** The toast stack the provider would draw at the root. */
  stack: ReactNode;
  /** Outlet ids in mount order; the last one draws the stack. */
  outlets: readonly number[];
  /** Registers an outlet and returns the function that removes it. */
  claim: (id: number) => () => void;
}

export const ToastOutletContext = createContext<ToastOutletContextValue | null>(null);

let nextOutletId = 0;

export function ModalToastOutlet() {
  const context = useContext(ToastOutletContext);
  const id = useRef<number | null>(null);
  if (id.current === null) id.current = ++nextOutletId;
  const claim = context?.claim;
  useEffect(() => claim?.(id.current!), [claim]);
  if (!context || context.outlets[context.outlets.length - 1] !== id.current) return null;
  return <>{context.stack}</>;
}

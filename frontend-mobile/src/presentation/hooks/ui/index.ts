/**
 * Utility hooks — UI infrastructure, domain-agnostic.
 */
import { useState, useEffect, useRef, useCallback } from "react";
import {
  hapticsService,
  type HapticImpact,
  type HapticNotification,
} from "@/application/services/haptics.service";

// ─── useDebounce ──────────────────────────────────────────────────────────────
export function useDebounce<T>(value: T, delay = 400): T {
  const [debouncedValue, updateDebouncedValue] = useState<T>(value);
  useEffect(() => {
    const handler = setTimeout(() => updateDebouncedValue(value), delay);
    return () => clearTimeout(handler);
  }, [value, delay]);
  return debouncedValue;
}

// ─── useHaptics ───────────────────────────────────────────────────────────────
export function useHaptics() {
  const impact = useCallback((style: HapticImpact = "light") => {
    hapticsService.impact(style);
  }, []);

  const selection = useCallback(() => {
    hapticsService.selection();
  }, []);

  const notification = useCallback((type: HapticNotification) => {
    hapticsService.notification(type);
  }, []);

  return { impact, selection, notification };
}

// ─── useBoolean ───────────────────────────────────────────────────────────────
export function useBoolean(initial = false) {
  const [value, updateValue] = useState(initial);
  const setTrue = useCallback(() => updateValue(true), []);
  const setFalse = useCallback(() => updateValue(false), []);
  const toggle = useCallback(() => updateValue((v) => !v), []);
  return { value, setTrue, setFalse, toggle, updateValue };
}

// ─── useTimeout ───────────────────────────────────────────────────────────────
export function useTimeout(callback: () => void, delay: number | null) {
  const savedCallback = useRef(callback);
  useEffect(() => { savedCallback.current = callback; }, [callback]);
  useEffect(() => {
    if (delay === null) return;
    const id = setTimeout(() => savedCallback.current(), delay);
    return () => clearTimeout(id);
  }, [delay]);
}

// ─── useGeolocation ───────────────────────────────────────────────────────────
export { useGeolocation, type GeolocationState } from "./useGeolocation";

// ─── useShortScreen ───────────────────────────────────────────────────────────
export { isShortScreen, SHORT_SCREEN_MAX_HEIGHT, useShortScreen } from "./useShortScreen";

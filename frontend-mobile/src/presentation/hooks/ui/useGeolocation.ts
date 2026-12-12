/**
 * Device location shared by every screen that shows nearby content.
 *
 * Mounting never shows the system prompt: it only reads the permission. A granted permission
 * resolves the position once (the application service shares and caches the fix); otherwise the
 * screens explain why the location helps and offer `requestPermission`, or `openSettings` once
 * the system no longer shows its prompt. Without a location every screen keeps global browsing.
 */
import { useEffect, useSyncExternalStore } from "react";
import { Linking } from "react-native";
import { applicationLifecycleService } from "@/application/services/applicationLifecycle.service";
import {
  locationService,
  type LocationFailure,
  type LocationPermission,
} from "@/application/services/location.service";

export interface GeolocationSnapshot {
  latitude: number | null;
  longitude: number | null;
  error: LocationFailure | null;
  loading: boolean;
  /** Nobody answered the system prompt yet: show the explanation and the enable action. */
  needsPermission: boolean;
  /** False when only the device settings can grant the permission again. */
  canAskAgain: boolean;
}

export interface GeolocationState extends GeolocationSnapshot {
  requestPermission: () => Promise<void>;
  openSettings: () => void;
}

const initialSnapshot: GeolocationSnapshot = {
  latitude: null,
  longitude: null,
  error: null,
  loading: false,
  needsPermission: false,
  canAskAgain: true,
};

let snapshot = initialSnapshot;
let started = false;
let busy = false;
const listeners = new Set<() => void>();
let stopLifecycle: (() => void) | null = null;

function publish(next: Partial<GeolocationSnapshot>) {
  snapshot = { ...snapshot, ...next };
  listeners.forEach((listener) => listener());
}

async function locate() {
  publish({ loading: true, error: null, needsPermission: false });
  const result = await locationService.getGrantedLocation();
  publish(
    result.ok
      ? { latitude: result.latitude, longitude: result.longitude, error: null, loading: false, canAskAgain: true }
      : { latitude: null, longitude: null, error: result.reason, loading: false },
  );
}

async function apply(permission: LocationPermission) {
  if (permission.status === "granted") return locate();
  publish({
    latitude: null,
    longitude: null,
    loading: false,
    needsPermission: permission.status === "undetermined",
    error: permission.status === "denied" ? "permission_denied" : null,
    canAskAgain: permission.canAskAgain,
  });
}

/** Serializes permission work so overlapping screens never start a second check or prompt. */
async function exclusive(work: () => Promise<void>) {
  if (busy) return;
  busy = true;
  try {
    await work();
  } finally {
    busy = false;
  }
}

function start() {
  if (started) return;
  started = true;
  publish({ loading: true });
  void exclusive(async () => apply(await locationService.readPermission()));
  // A permission granted in the device settings applies as soon as the app is back.
  stopLifecycle = applicationLifecycleService.subscribe({
    onFocus: () => {
      if (snapshot.latitude !== null || (!snapshot.needsPermission && !snapshot.error)) return;
      void exclusive(async () => apply(await locationService.readPermission()));
    },
    onFocusLost: () => undefined,
  });
}

function requestPermission(): Promise<void> {
  return exclusive(async () => apply(await locationService.requestPermission()));
}

function openSettings() {
  void Linking.openSettings().catch(() => undefined);
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

const read = () => snapshot;

export function useGeolocation(): GeolocationState {
  useEffect(start, []);
  const current = useSyncExternalStore(subscribe, read, read);
  return { ...current, requestPermission, openSettings };
}

/** Test seam: forgets the shared state so each test starts from a fresh app launch. */
export function resetGeolocationForTests() {
  stopLifecycle?.();
  stopLifecycle = null;
  snapshot = initialSnapshot;
  started = false;
  busy = false;
  listeners.clear();
}

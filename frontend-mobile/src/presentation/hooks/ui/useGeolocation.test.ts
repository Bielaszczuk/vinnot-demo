import { afterEach, beforeEach, describe, expect, it, jest } from "@jest/globals";
import { Linking } from "react-native";
import { act, renderHook, waitFor } from "@testing-library/react-native";
import { locationService } from "@/application/services/location.service";
import { applicationLifecycleService } from "@/application/services/applicationLifecycle.service";
import { resetGeolocationForTests, useGeolocation } from "./useGeolocation";

jest.mock("@/application/services/location.service", () => ({
  locationService: {
    readPermission: jest.fn(),
    requestPermission: jest.fn(),
    getGrantedLocation: jest.fn(),
  },
}));
jest.mock("@/application/services/applicationLifecycle.service", () => ({
  applicationLifecycleService: { subscribe: jest.fn() },
}));

const service = jest.mocked(locationService);
const lifecycle = jest.mocked(applicationLifecycleService);
let onFocus: () => void = () => undefined;
const stopLifecycle = jest.fn();

describe("useGeolocation", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    lifecycle.subscribe.mockImplementation((handlers) => {
      onFocus = handlers.onFocus;
      return stopLifecycle;
    });
    service.getGrantedLocation.mockResolvedValue({ ok: true, latitude: -32.9, longitude: -68.8 });
  });
  afterEach(() => resetGeolocationForTests());

  it("explains before asking: mounting never shows the system prompt", async () => {
    service.readPermission.mockResolvedValue({ status: "undetermined", canAskAgain: true });
    const { result } = renderHook(() => useGeolocation());

    await waitFor(() => expect(result.current.needsPermission).toBe(true));
    expect(result.current).toMatchObject({ latitude: null, longitude: null, error: null, loading: false });
    expect(service.requestPermission).not.toHaveBeenCalled();
    expect(service.getGrantedLocation).not.toHaveBeenCalled();
  });

  it("resolves one shared position for every screen when the permission is granted", async () => {
    service.readPermission.mockResolvedValue({ status: "granted", canAskAgain: true });
    const home = renderHook(() => useGeolocation());
    const wines = renderHook(() => useGeolocation());
    const events = renderHook(() => useGeolocation());

    await waitFor(() => expect(events.result.current.latitude).toBe(-32.9));
    expect(home.result.current).toMatchObject({ latitude: -32.9, longitude: -68.8, error: null, loading: false });
    expect(wines.result.current.longitude).toBe(-68.8);
    expect(service.readPermission).toHaveBeenCalledTimes(1);
    expect(service.getGrantedLocation).toHaveBeenCalledTimes(1);
  });

  it("asks only when the person taps enable, and every screen gets the position", async () => {
    service.readPermission.mockResolvedValue({ status: "undetermined", canAskAgain: true });
    service.requestPermission.mockResolvedValue({ status: "granted", canAskAgain: true });
    const home = renderHook(() => useGeolocation());
    const events = renderHook(() => useGeolocation());
    await waitFor(() => expect(home.result.current.needsPermission).toBe(true));

    await act(() => events.result.current.requestPermission());

    expect(service.requestPermission).toHaveBeenCalledTimes(1);
    expect(home.result.current).toMatchObject({ latitude: -32.9, needsPermission: false, error: null });
  });

  it("keeps global browsing after a denial and offers the settings once the prompt is blocked", async () => {
    const openSettings = jest.spyOn(Linking, "openSettings").mockResolvedValue(undefined);
    service.readPermission.mockResolvedValue({ status: "undetermined", canAskAgain: true });
    service.requestPermission.mockResolvedValue({ status: "denied", canAskAgain: false });
    const { result } = renderHook(() => useGeolocation());
    await waitFor(() => expect(result.current.needsPermission).toBe(true));

    await act(() => result.current.requestPermission());

    expect(result.current).toMatchObject({
      latitude: null,
      error: "permission_denied",
      needsPermission: false,
      canAskAgain: false,
      loading: false,
    });
    result.current.openSettings();
    expect(openSettings).toHaveBeenCalledTimes(1);
    openSettings.mockRestore();
  });

  it("applies a permission granted in the device settings when the app comes back", async () => {
    service.readPermission.mockResolvedValueOnce({ status: "denied", canAskAgain: false });
    const { result } = renderHook(() => useGeolocation());
    await waitFor(() => expect(result.current.error).toBe("permission_denied"));

    service.readPermission.mockResolvedValueOnce({ status: "granted", canAskAgain: true });
    await act(async () => onFocus());

    await waitFor(() => expect(result.current.latitude).toBe(-32.9));
    expect(result.current.error).toBeNull();
  });

  it("does not read the permission again on return once the position is known", async () => {
    service.readPermission.mockResolvedValue({ status: "granted", canAskAgain: true });
    const { result } = renderHook(() => useGeolocation());
    await waitFor(() => expect(result.current.latitude).toBe(-32.9));

    await act(async () => onFocus());

    expect(service.readPermission).toHaveBeenCalledTimes(1);
  });

  it("reports an unavailable position without blocking the screens", async () => {
    service.readPermission.mockResolvedValue({ status: "granted", canAskAgain: true });
    service.getGrantedLocation.mockResolvedValue({ ok: false, reason: "location_unavailable" });
    const { result } = renderHook(() => useGeolocation());

    await waitFor(() => expect(result.current.error).toBe("location_unavailable"));
    expect(result.current).toMatchObject({ latitude: null, loading: false, needsPermission: false });
  });

  it("ignores a second enable tap while the prompt is open", async () => {
    service.readPermission.mockResolvedValue({ status: "undetermined", canAskAgain: true });
    let answer: (value: { status: "granted"; canAskAgain: boolean }) => void = () => undefined;
    service.requestPermission.mockReturnValue(new Promise((resolve) => { answer = resolve; }));
    const { result } = renderHook(() => useGeolocation());
    await waitFor(() => expect(result.current.needsPermission).toBe(true));

    let first: Promise<void> = Promise.resolve();
    act(() => {
      first = result.current.requestPermission();
      void result.current.requestPermission();
    });
    await act(async () => {
      answer({ status: "granted", canAskAgain: true });
      await first;
    });

    expect(service.requestPermission).toHaveBeenCalledTimes(1);
    expect(result.current.latitude).toBe(-32.9);
  });

  it("stops listening to the app lifecycle when reset", async () => {
    service.readPermission.mockResolvedValue({ status: "granted", canAskAgain: true });
    renderHook(() => useGeolocation());
    await waitFor(() => expect(lifecycle.subscribe).toHaveBeenCalledTimes(1));
    resetGeolocationForTests();
    expect(stopLifecycle).toHaveBeenCalledTimes(1);
  });
});

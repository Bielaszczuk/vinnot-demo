import { describe, expect, it, jest } from "@jest/globals";
import { renderHook } from "@testing-library/react-native";
import type { GeolocationState } from "@/presentation/hooks/ui";
import { useLocationPermissionAction } from "./useLocationPermissionAction";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));

function geo(fields: Partial<GeolocationState>): GeolocationState {
  return {
    latitude: null,
    longitude: null,
    error: null,
    loading: false,
    needsPermission: false,
    canAskAgain: true,
    requestPermission: jest.fn(async () => undefined),
    openSettings: jest.fn(),
    ...fields,
  };
}

describe("useLocationPermissionAction", () => {
  it("asks for the permission when it was never asked or can still be asked", () => {
    for (const state of [geo({ needsPermission: true }), geo({ error: "permission_denied", canAskAgain: true })]) {
      const { result } = renderHook(() => useLocationPermissionAction(state));
      expect(result.current?.label).toBe("location.enable");
      result.current?.onPress();
      expect(state.requestPermission).toHaveBeenCalledTimes(1);
    }
  });

  it("opens the device settings once the system prompt is blocked", () => {
    const state = geo({ error: "permission_denied", canAskAgain: false });
    const { result } = renderHook(() => useLocationPermissionAction(state));
    expect(result.current?.label).toBe("common.openSettings");
    result.current?.onPress();
    expect(state.openSettings).toHaveBeenCalledTimes(1);
  });

  it("offers nothing when the location is known or the device could not resolve it", () => {
    expect(renderHook(() => useLocationPermissionAction(geo({ latitude: 1, longitude: 2 }))).result.current).toBeNull();
    expect(renderHook(() => useLocationPermissionAction(geo({ error: "location_unavailable" }))).result.current).toBeNull();
  });
});

import { beforeEach, describe, expect, it, jest } from "@jest/globals";
import { locationGateway } from "@/infrastructure/device/location.gateway";
import { LOCATION_CACHE_TTL_MS, locationService } from "./location.service";

jest.mock("@/infrastructure/device/location.gateway", () => ({
  locationGateway: {
    getForegroundPermission: jest.fn(),
    requestForegroundPermission: jest.fn(),
    getCurrentPosition: jest.fn(),
    reverseGeocode: jest.fn(),
  },
}));

const gatewayMock = locationGateway as jest.Mocked<typeof locationGateway>;

let now = 0;

describe("locationService", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    // Each test starts after the previous test's cached position expired.
    now += LOCATION_CACHE_TTL_MS * 10;
    jest.spyOn(Date, "now").mockImplementation(() => now);
  });

  it("does not request coordinates when location permission is denied", async () => {
    gatewayMock.requestForegroundPermission.mockResolvedValue(false);

    await expect(locationService.getCurrentLocation()).resolves.toEqual({
      ok: false,
      reason: "permission_denied",
    });
    expect(gatewayMock.getCurrentPosition).not.toHaveBeenCalled();
  });

  it("returns the current coordinates when the device resolves them", async () => {
    gatewayMock.requestForegroundPermission.mockResolvedValue(true);
    gatewayMock.getCurrentPosition.mockResolvedValue({
      latitude: -34.6037,
      longitude: -58.3816,
    });

    await expect(locationService.getCurrentLocation()).resolves.toEqual({
      ok: true,
      latitude: -34.6037,
      longitude: -58.3816,
    });
  });

  it("normalizes device failures without leaking platform errors", async () => {
    gatewayMock.requestForegroundPermission.mockRejectedValue(new Error("device failure"));

    await expect(locationService.getCurrentLocation()).resolves.toEqual({
      ok: false,
      reason: "location_unavailable",
    });
  });

  it("maps the native reverse-geocoding response to the application contract", async () => {
    gatewayMock.reverseGeocode.mockResolvedValue({
      country: "Argentina",
      isoCountryCode: "AR",
    });

    await expect(
      locationService.resolveCountry({ latitude: -34.6037, longitude: -58.3816 }),
    ).resolves.toEqual({
      country: "Argentina",
      countryCode: "AR",
    });
  });

  it("returns null when reverse geocoding has no result or fails", async () => {
    gatewayMock.reverseGeocode.mockResolvedValueOnce(null);
    await expect(locationService.resolveCountry({ latitude: 0, longitude: 0 }))
      .resolves.toBeNull();

    gatewayMock.reverseGeocode.mockRejectedValueOnce(new Error("offline"));
    await expect(locationService.resolveCountry({ latitude: 0, longitude: 0 }))
      .resolves.toBeNull();
  });

  it("shares one device fix between screens and reuses it while it is recent", async () => {
    gatewayMock.requestForegroundPermission.mockResolvedValue(true);
    let resolveFix: (value: { latitude: number; longitude: number }) => void = () => undefined;
    gatewayMock.getCurrentPosition.mockReturnValueOnce(new Promise((resolve) => { resolveFix = resolve; }));

    const first = locationService.getCurrentLocation();
    const second = locationService.getGrantedLocation();
    await Promise.resolve();
    resolveFix({ latitude: -32.9, longitude: -68.8 });
    const located = { ok: true, latitude: -32.9, longitude: -68.8 };
    await expect(Promise.all([first, second])).resolves.toEqual([located, located]);

    now += LOCATION_CACHE_TTL_MS - 1;
    await expect(locationService.getGrantedLocation()).resolves.toEqual(located);
    expect(gatewayMock.getCurrentPosition).toHaveBeenCalledTimes(1);

    now += 1;
    gatewayMock.getCurrentPosition.mockResolvedValueOnce({ latitude: -33, longitude: -69 });
    await expect(locationService.getGrantedLocation()).resolves.toEqual({ ok: true, latitude: -33, longitude: -69 });
    expect(gatewayMock.getCurrentPosition).toHaveBeenCalledTimes(2);
  });

  it("does not cache a failed fix", async () => {
    gatewayMock.getCurrentPosition.mockRejectedValueOnce(new Error("GPS off"));
    await expect(locationService.getGrantedLocation()).resolves.toEqual({ ok: false, reason: "location_unavailable" });
    gatewayMock.getCurrentPosition.mockResolvedValueOnce({ latitude: 1, longitude: 2 });
    await expect(locationService.getGrantedLocation()).resolves.toEqual({ ok: true, latitude: 1, longitude: 2 });
  });

  it("reads the permission without prompting and assumes it is undetermined when the read fails", async () => {
    gatewayMock.getForegroundPermission.mockResolvedValueOnce({ status: "denied", canAskAgain: false });
    await expect(locationService.readPermission()).resolves.toEqual({ status: "denied", canAskAgain: false });
    gatewayMock.getForegroundPermission.mockRejectedValueOnce(new Error("unavailable"));
    await expect(locationService.readPermission()).resolves.toEqual({ status: "undetermined", canAskAgain: true });
    expect(gatewayMock.requestForegroundPermission).not.toHaveBeenCalled();
  });

  it("requests the permission and reports whether the prompt can be shown again", async () => {
    gatewayMock.requestForegroundPermission.mockResolvedValueOnce(true);
    await expect(locationService.requestPermission()).resolves.toEqual({ status: "granted", canAskAgain: true });

    gatewayMock.requestForegroundPermission.mockResolvedValueOnce(false);
    gatewayMock.getForegroundPermission.mockResolvedValueOnce({ status: "denied", canAskAgain: false });
    await expect(locationService.requestPermission()).resolves.toEqual({ status: "denied", canAskAgain: false });

    gatewayMock.requestForegroundPermission.mockRejectedValueOnce(new Error("unavailable"));
    await expect(locationService.requestPermission()).resolves.toEqual({ status: "denied", canAskAgain: false });
  });
});

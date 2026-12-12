import { pushNotificationsGateway } from "@/infrastructure/device/pushNotifications.gateway";
import { featureFlags } from "@/shared/config/featureFlags";

jest.mock("expo-device", () => ({ isDevice: false }));
jest.mock("expo-constants", () => ({ __esModule: true, default: { expoConfig: {} } }));
jest.mock("expo-notifications", () => ({ AndroidImportance: { HIGH: 4, DEFAULT: 3, LOW: 2 } }));
jest.mock("@/shared/config/featureFlags", () => ({ featureFlags: { pushOnSimulator: false } }));

const flags = featureFlags as { pushOnSimulator: boolean };

afterEach(() => {
  flags.pushOnSimulator = false;
});

it("keeps simulators unsupported by default", () => {
  expect(pushNotificationsGateway.isSupported()).toBe(false);
});

it("lets a development build opt simulators in, so the permission sheet and tap routing can be tried with simctl push", () => {
  flags.pushOnSimulator = true;
  expect(pushNotificationsGateway.isSupported()).toBe(true);
});

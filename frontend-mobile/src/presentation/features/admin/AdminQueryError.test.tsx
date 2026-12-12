import { fireEvent, render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { AdminQueryError } from "./AdminQueryError";
import { illustrations } from "@/shared/illustrations";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));

it.each([
  [{ code: "NETWORK_ERROR" }, illustrations.offline],
  [{ status: 403 }, illustrations.forbidden],
  [{ status: 503 }, illustrations.unavailable],
  [undefined, illustrations.server],
])("draws a failed admin read (%o) with the illustration of the failure and retries", (error, art) => {
  const retry = jest.fn();
  render(<AdminQueryError error={error} retry={retry} />);
  expect(screen.UNSAFE_getByType(Image).props.source).toBe(art);
  expect(screen.getByRole("header", { name: "admin.feedback.loadError" })).toBeTruthy();
  fireEvent.press(screen.getByRole("button", { name: "common.retry" }));
  expect(retry).toHaveBeenCalledTimes(1);
});

import { fireEvent, render, screen } from "@testing-library/react-native";
import { Image } from "expo-image";
import { WineComparisonErrorState } from "./WineComparisonErrorState";
import { illustrations } from "@/shared/illustrations";

jest.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key }),
}));

describe("WineComparisonErrorState", () => {
  it.each([
    ["AI_COMPARISON_UNAVAILABLE", 503],
    ["INTERNAL_ERROR", 500],
    ["VALIDATION_ERROR", 400],
    [undefined, undefined],
  ])("does not misreport %s as an internet failure", (code, status) => {
    const retry = jest.fn();
    render(<WineComparisonErrorState error={{ message: "Failed", code, status }} onRetry={retry} />);
    expect(screen.getByText("compare.error.serviceDescription")).toBeTruthy();
    expect(screen.queryByText("compare.error.networkDescription")).toBeNull();
    fireEvent.press(screen.getByText("compare.error.retry"));
    expect(retry).toHaveBeenCalledTimes(1);
  });

  it("shows connectivity advice only for transport failures", () => {
    render(<WineComparisonErrorState error={{ message: "Offline", code: "NETWORK_ERROR" }} onRetry={jest.fn()} />);
    expect(screen.getByText("compare.error.networkDescription")).toBeTruthy();
  });

  it("distinguishes timeouts from connectivity and provider errors", () => {
    render(<WineComparisonErrorState error={{ message: "Timed out", code: "TIMEOUT" }} onRetry={jest.fn()} />);
    expect(screen.getByText("compare.error.timeoutTitle")).toBeTruthy();
    expect(screen.queryByText("compare.error.networkDescription")).toBeNull();
  });
});

it.each([
  [{ code: "TIMEOUT", message: "" }, illustrations.timeout, "compare.error.timeoutTitle", "compare.error.timeoutDescription"],
  [{ code: "NETWORK_ERROR", message: "" }, illustrations.offline, "compare.error.networkTitle", "compare.error.networkDescription"],
  [{ status: 503, message: "" }, illustrations.unavailable, "compare.error.networkTitle", "compare.error.serviceDescription"],
])("draws a failed comparison with the illustration of the failure (%o)", (error, art, title, description) => {
  const onRetry = jest.fn();
  render(<WineComparisonErrorState error={error as never} onRetry={onRetry} />);
  const image = screen.UNSAFE_getByType(Image);
  expect(image.props.source).toBe(art);
  expect(image.props.accessible).toBe(false);
  expect(screen.getByRole("header", { name: title })).toBeTruthy();
  expect(screen.getByText(description)).toBeTruthy();
  fireEvent.press(screen.getByRole("button", { name: "compare.error.retry" }));
  expect(onRetry).toHaveBeenCalledTimes(1);
});

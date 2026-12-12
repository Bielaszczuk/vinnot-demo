import { describe, expect, it, jest } from "@jest/globals";
import { fireEvent, render } from "@testing-library/react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { RenderFailureScreen } from "./RenderFailureScreen";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));

describe("RenderFailureScreen", () => {
  it("keeps clear of the notch with the safe-area view and retries the render", () => {
    const retry = jest.fn(async () => undefined);
    const screen = render(<RenderFailureScreen error={new Error("boom")} retry={retry} />);

    expect(screen.UNSAFE_getByType(SafeAreaView)).toBeTruthy();
    fireEvent.press(screen.getByText("common.retry"));
    expect(retry).toHaveBeenCalledTimes(1);
  });
});

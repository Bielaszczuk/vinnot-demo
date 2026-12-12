import { InputAccessoryView, Keyboard, Platform } from "react-native";
import { fireEvent, render, screen } from "@testing-library/react-native";
import { TextField } from "./TextField";

jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));

describe("keyboard dismiss key", () => {
  const platform = Platform.OS;
  afterEach(() => {
    Platform.OS = platform;
  });

  // iOS number and phone pads have no return key: the field adds a Done bar above them.
  it.each(["number-pad", "decimal-pad", "numeric", "phone-pad"] as const)(
    "adds a Done key above the iOS %s keyboard that hides it",
    (keyboardType) => {
      Platform.OS = "ios";
      const dismiss = jest.spyOn(Keyboard, "dismiss").mockImplementation(() => undefined);
      render(<TextField label="Capacity" keyboardType={keyboardType} />);

      const input = screen.getByLabelText("Capacity");
      const accessory = screen.UNSAFE_getByType(InputAccessoryView);
      expect(input.props.inputAccessoryViewID).toBe(accessory.props.nativeID);
      fireEvent.press(screen.getByRole("button", { name: "common.done" }));
      expect(dismiss).toHaveBeenCalledTimes(1);
      dismiss.mockRestore();
    },
  );

  it("adds nothing to keyboards that have their own return key, or on Android", () => {
    Platform.OS = "ios";
    render(<TextField label="Name" />);
    expect(screen.getByLabelText("Name").props.inputAccessoryViewID).toBeUndefined();
    expect(screen.UNSAFE_queryByType(InputAccessoryView)).toBeNull();

    Platform.OS = "android";
    render(<TextField label="Phone" keyboardType="phone-pad" />);
    expect(screen.getByLabelText("Phone").props.inputAccessoryViewID).toBeUndefined();
  });
});

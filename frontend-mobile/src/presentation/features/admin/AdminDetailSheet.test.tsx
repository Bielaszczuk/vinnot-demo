import { act, fireEvent, render, screen, within } from "@testing-library/react-native";
import { AccessibilityInfo, Button, Modal, Text } from "react-native";
import { ToastProvider, useToast } from "@/presentation/providers/ToastProvider";
import { useReduceMotionEnabled } from "@/presentation/hooks/useReduceMotionEnabled";
import { AdminDetailSheet } from "./AdminDetailSheet";

jest.mock("@/presentation/hooks/useReduceMotionEnabled", () => ({ useReduceMotionEnabled: jest.fn(() => false) }));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("react-native-safe-area-context", () => ({ useSafeAreaInsets: () => ({ top: 0, bottom: 0 }) }));

function renderSheet() {
  render(
    <AdminDetailSheet visible title="Detail" onClose={jest.fn()}>
      <Text>Body</Text>
    </AdminDetailSheet>,
  );
  return screen.UNSAFE_getByType(Modal);
}

it("slides the sheet up when Reduce Motion is off", () => {
  jest.mocked(useReduceMotionEnabled).mockReturnValue(false);
  expect(renderSheet().props.animationType).toBe("slide");
});

it("fades the sheet in under Reduce Motion", () => {
  jest.mocked(useReduceMotionEnabled).mockReturnValue(true);
  expect(renderSheet().props.animationType).toBe("fade");
});

function FailingScreen({ sheetOpen }: { sheetOpen: boolean }) {
  // The screen's view model owns the toast API, outside the sheet, as admin screens do.
  const { showError } = useToast();
  return (
    <>
      <Button title="Fail" onPress={() => showError("Choose a future date")} />
      <AdminDetailSheet visible={sheetOpen} title="Detail" onClose={jest.fn()}>
        <Text>Body</Text>
      </AdminDetailSheet>
    </>
  );
}

it("draws a screen's error toast inside the open sheet, above the modal", async () => {
  jest.spyOn(AccessibilityInfo, "isReduceMotionEnabled").mockResolvedValue(true);
  jest.spyOn(AccessibilityInfo, "isScreenReaderEnabled").mockResolvedValue(true);
  render(<ToastProvider><FailingScreen sheetOpen /></ToastProvider>);
  await act(async () => { fireEvent.press(screen.getByText("Fail")); });
  const modal = screen.UNSAFE_getByType(Modal);
  expect(within(modal).getByText("Choose a future date")).toBeTruthy();
  expect(screen.getAllByText("Choose a future date")).toHaveLength(1);
});

it("keeps drawing toasts at the root while no sheet is open", async () => {
  jest.spyOn(AccessibilityInfo, "isReduceMotionEnabled").mockResolvedValue(true);
  jest.spyOn(AccessibilityInfo, "isScreenReaderEnabled").mockResolvedValue(true);
  render(<ToastProvider><FailingScreen sheetOpen={false} /></ToastProvider>);
  await act(async () => { fireEvent.press(screen.getByText("Fail")); });
  expect(screen.getAllByText("Choose a future date")).toHaveLength(1);
});

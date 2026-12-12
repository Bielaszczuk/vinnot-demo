import type { ReactNode } from "react";
import { fireEvent, render, screen, within } from "@testing-library/react-native";
import { EventEditorSheet } from "./EventEditorSheet";

const mockSubmit = jest.fn();
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("@/presentation/providers/ToastProvider", () => ({
  useToast: () => ({ showSuccess: jest.fn(), showError: jest.fn() }),
}));
jest.mock("./EventEditorFields", () => ({ EventEditorFields: () => null }));
jest.mock("./EventDraftNotice", () => ({ EventDraftNotice: () => null }));
jest.mock("./useEventEditor", () => ({
  toEventEditorPayload: (values: unknown) => values,
  useEventEditor: () => ({
    form: {
      handleSubmit: () => mockSubmit,
      formState: { isSubmitting: false },
      setError: jest.fn(),
    },
    draft: { blocked: false, status: "ready", complete: jest.fn(), persist: jest.fn(async () => true) },
    searchAddress: "",
    changeSearch: jest.fn(),
    runGeocode: jest.fn(),
    isGeocoding: false,
    selectLocation: jest.fn(),
  }),
}));
jest.mock("@/presentation/components/ui/BottomSheet", () => {
  const { forwardRef, useImperativeHandle } = jest.requireActual("react");
  const { View } = jest.requireActual("react-native");
  return {
    BottomSheetBackdrop: () => null,
    BottomSheetScrollView: forwardRef(({ children }: { children: ReactNode }, _ref: unknown) => (
      <View testID="sheet-scroll">{children}</View>
    )),
    BottomSheetStickyFooter: ({ children }: { children: ReactNode }) => <View testID="sheet-footer">{children}</View>,
    BottomSheetModal: forwardRef(
      ({ children, footerComponent: Footer }: { children: ReactNode; footerComponent?: (props: object) => ReactNode },
        ref: unknown) => {
        useImperativeHandle(ref, () => ({ present: jest.fn(), dismiss: jest.fn() }));
        return <>{children}{Footer ? <Footer /> : null}</>;
      },
    ),
  };
});

// Save and close stay pinned at the bottom of the editor, above the keyboard (QM3-11, QM5-5).
it("pins create and close in the footer instead of at the end of the scroll", () => {
  render(<EventEditorSheet visible onClose={jest.fn()} onSave={jest.fn()} saving={false} />);

  const footer = within(screen.getByTestId("sheet-footer"));
  expect(within(screen.getByTestId("sheet-scroll")).queryByText("events.createEvent")).toBeNull();
  fireEvent.press(footer.getByText("events.createEvent"));
  expect(mockSubmit).toHaveBeenCalledTimes(1);
  expect(footer.getByText("eventDraft.close")).toBeTruthy();
});

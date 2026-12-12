import type { ReactNode } from "react";
import { act, fireEvent, render, screen, within } from "@testing-library/react-native";
import { Alert } from "react-native";
import { CommunityActions } from "./CommunityActions";

const mockPresent = jest.fn();
const mockSheetProps: { showBackButton?: boolean; snapPoints?: (string | number)[] }[] = [];
let mockWindowHeight = 844;
jest.mock("react-native/Libraries/Utilities/useWindowDimensions", () => ({
  __esModule: true,
  default: () => ({ width: 375, height: mockWindowHeight, scale: 2, fontScale: 1 }),
}));
const mockDismiss = jest.fn();
const mockSuccess = jest.fn();
const mockError = jest.fn();
const mockState = {
  user: { id: "reader" } as { id: string } | null,
  report: {
    mutateAsync: jest.fn(),
    reset: jest.fn(),
    isPending: false,
    isError: false,
    isSuccess: false,
    error: undefined as unknown,
  },
  block: { mutate: jest.fn(), isPending: false, isError: false, error: undefined as unknown },
};
jest.mock("@/presentation/hooks/queries/community/useCommunity", () => ({
  useCommunityActions: () => mockState,
}));
jest.mock("@/presentation/providers/ToastProvider", () => ({
  useToast: () => ({ showSuccess: mockSuccess, showError: mockError }),
}));
jest.mock("react-i18next", () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock("@/presentation/components/ui/BottomSheet", () => {
  const { forwardRef, useImperativeHandle } = jest.requireActual("react");
  return {
    BottomSheetBackdrop: () => null,
    BottomSheetScrollView: ({
      children,
      onContentSizeChange,
    }: {
      children: ReactNode;
      onContentSizeChange?: (width: number, height: number) => void;
    }) => {
      const { View } = jest.requireActual("react-native");
      return <View testID="sheet-scroll" onContentSizeChange={onContentSizeChange}>{children}</View>;
    },
    BottomSheetStickyFooter: ({ children }: { children: ReactNode }) => {
      const { View } = jest.requireActual("react-native");
      return <View testID="sheet-footer">{children}</View>;
    },
    BottomSheetModal: forwardRef(
      (
        { children, onDismiss, footerComponent: Footer, showBackButton, snapPoints }:
          {
            children: ReactNode;
            onDismiss?: () => void;
            footerComponent?: (props: object) => ReactNode;
            showBackButton?: boolean;
            snapPoints?: (string | number)[];
          },
        ref: unknown,
      ) => {
        mockSheetProps.push({ showBackButton, snapPoints });
        useImperativeHandle(ref, () => ({
          present: mockPresent,
          dismiss: () => {
            mockDismiss();
            onDismiss?.();
          },
        }));
        return <>{children}{Footer ? <Footer /> : null}</>;
      },
    ),
  };
});

const MORE = "community.moreOptions";

beforeEach(() => {
  jest.clearAllMocks();
  mockWindowHeight = 844;
  mockSheetProps.length = 0;
  mockState.user = { id: "reader" };
  Object.assign(mockState.report, { isPending: false, isError: false, error: undefined });
  Object.assign(mockState.block, { isPending: false, isError: false, error: undefined });
});

function openMenu() {
  fireEvent.press(screen.getByRole("button", { name: MORE }));
}

describe("community actions menu", () => {
  it("replaces the inline links with one three-dots button that opens the sheet", () => {
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);

    const trigger = screen.getByRole("button", { name: MORE });
    expect(trigger.props.hitSlop).toBe(4);
    openMenu();

    expect(mockState.report.reset).toHaveBeenCalled();
    expect(mockPresent).toHaveBeenCalledTimes(1);
    expect(screen.getByText("community.report")).toBeTruthy();
    expect(screen.getByText("community.reportUser")).toBeTruthy();
    expect(screen.getByText("community.block")).toBeTruthy();
    expect(screen.getByText("community.cancel")).toBeTruthy();
    expect(screen.queryByLabelText("community.details")).toBeNull();
  });

  it.each([
    ["without an author", { targetType: "EVENT", authorId: undefined, allowBlock: true }, false, false],
    ["for a user target", { targetType: "USER", authorId: "author", allowBlock: true }, false, true],
    ["when blocking is not allowed", { targetType: "COMMENT", authorId: "author", allowBlock: false }, true, false],
  ] as const)("lists only the permitted options %s", (_case, props, reportUser, blockUser) => {
    render(<CommunityActions variant="menu" targetId="target" {...props} />);

    expect(screen.getByText(props.targetType === "USER" ? "community.reportUser" : "community.report")).toBeTruthy();
    expect(screen.queryAllByText("community.reportUser").length > (props.targetType === "USER" ? 1 : 0)).toBe(reportUser);
    expect(!!screen.queryByText("community.block")).toBe(blockUser);
  });

  it("calls the report on a user profile Report user, like the sheet title and the web", async () => {
    mockState.report.mutateAsync.mockResolvedValueOnce({ id: "receipt" });
    render(<CommunityActions variant="menu" targetType="USER" targetId="author" authorId="author" />);
    openMenu();

    expect(screen.queryByText("community.report")).toBeNull();
    expect(screen.getAllByText("community.reportUser")).toHaveLength(1);
    fireEvent.press(screen.getByText("community.reportUser"));
    expect(screen.getAllByText("community.reportUser")).toHaveLength(1);
    await act(async () => {
      fireEvent.press(screen.getByText("community.send"));
    });
    expect(mockState.report.mutateAsync).toHaveBeenCalledWith(
      expect.objectContaining({ targetType: "USER", targetId: "author" }),
    );
  });

  it("hides the menu from anonymous visitors, the author and the owner", () => {
    mockState.user = null;
    const view = render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    expect(screen.queryByRole("button", { name: MORE })).toBeNull();

    mockState.user = { id: "author" };
    view.rerender(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    expect(screen.queryByRole("button", { name: MORE })).toBeNull();

    mockState.user = { id: "organizer" };
    view.rerender(<CommunityActions variant="menu" targetType="EVENT" targetId="event" ownerId="organizer" />);
    expect(screen.queryByRole("button", { name: MORE })).toBeNull();
  });

  it("reports the content from the sheet, then confirms it inside the sheet with its illustration", async () => {
    mockState.report.mutateAsync.mockResolvedValueOnce({ id: "receipt" });
    render(<CommunityActions variant="menu" targetType="COMMENT" targetId="comment" authorId="author" />);
    openMenu();
    fireEvent.press(screen.getByText("community.report"));

    expect(screen.getByText("community.privacy")).toBeTruthy();
    fireEvent.press(screen.getByText("community.reasons.HARASSMENT"));
    fireEvent.changeText(screen.getByLabelText("community.details"), "Insults");
    await act(async () => {
      fireEvent.press(screen.getByText("community.send"));
    });

    expect(mockState.report.mutateAsync).toHaveBeenCalledWith({
      targetType: "COMMENT",
      targetId: "comment",
      reason: "HARASSMENT",
      description: "Insults",
    });
    expect(screen.queryByLabelText("community.details")).toBeNull();
    expect(mockSuccess).not.toHaveBeenCalled();
    expect(mockDismiss).not.toHaveBeenCalled();
    const { Image } = jest.requireActual("expo-image");
    const { illustrations } = jest.requireActual("@/shared/illustrations");
    expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.community);
    expect(screen.getByRole("header", { name: "community.sent" })).toBeTruthy();
    expect(screen.getByText("community.receiptHelp")).toBeTruthy();
    expect(screen.queryByTestId("sheet-footer")).toBeNull();
    fireEvent.press(screen.getByRole("button", { name: "common.close" }));
    expect(mockDismiss).toHaveBeenCalledTimes(1);
    expect(screen.queryByText("community.sent")).toBeNull();
  });

  it("grows the receipt to its content on an iPhone SE so Close is not cut off", async () => {
    mockWindowHeight = 667;
    mockState.report.mutateAsync.mockResolvedValueOnce({ id: "receipt" });
    render(<CommunityActions variant="menu" targetType="COMMENT" targetId="comment" authorId="author" />);
    openMenu();
    fireEvent.press(screen.getByText("community.report"));
    await act(async () => {
      fireEvent.press(screen.getByText("community.send"));
    });
    expect(mockSheetProps.at(-1)?.snapPoints).toEqual(["56%"]);
    act(() => {
      fireEvent(screen.getByTestId("sheet-scroll"), "contentSizeChange", 375, 420);
    });
    // 56% of 667 points is 373.5; 420 of content and the 24-point handle need 444.
    expect(mockSheetProps.at(-1)?.snapPoints).toEqual([444]);
  });

  it("reports the author as a user target", async () => {
    mockState.report.mutateAsync.mockResolvedValueOnce({ id: "receipt" });
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    openMenu();
    fireEvent.press(screen.getByText("community.reportUser"));
    await act(async () => {
      fireEvent.press(screen.getByText("community.send"));
    });

    expect(mockState.report.mutateAsync).toHaveBeenCalledWith({
      targetType: "USER",
      targetId: "author",
      reason: "SPAM",
      description: "",
    });
  });

  it("keeps the sheet and the draft open when the report fails", async () => {
    mockState.report.mutateAsync.mockImplementationOnce(async () => {
      Object.assign(mockState.report, { isError: true, error: { status: 422, code: "REPORT_LIMIT" } });
      throw new Error("limit");
    });
    const ui = () => <CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />;
    const view = render(ui());
    openMenu();
    fireEvent.press(screen.getByText("community.report"));
    fireEvent.press(screen.getByText("community.reasons.OTHER"));
    expect(screen.getByText("community.send")).toBeDisabled();
    fireEvent.changeText(screen.getByLabelText("community.details"), "Context");
    await act(async () => {
      fireEvent.press(screen.getByText("community.send"));
    });
    view.rerender(ui());

    expect(mockDismiss).not.toHaveBeenCalled();
    expect(mockSuccess).not.toHaveBeenCalled();
    expect(screen.getByLabelText("community.details").props.value).toBe("Context");
    expect(screen.getByRole("alert").props.children).toBe("community.errors.reportLimit");
  });

  // QM4-9: the sheet has its own Cancel, so it shows no Back button as well.
  it("offers Cancel without a second Back button", () => {
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    openMenu();
    expect(mockSheetProps.length).toBeGreaterThan(0);
    expect(mockSheetProps.every((props) => props.showBackButton === false)).toBe(true);
  });

  // QM4-9: a disabled send explains why: "Other" needs a few words.
  it("explains why send is disabled for Other until details are written", () => {
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    openMenu();
    fireEvent.press(screen.getByText("community.report"));
    expect(screen.queryByText("community.detailsRequired")).toBeNull();
    fireEvent.press(screen.getByText("community.reasons.OTHER"));
    expect(screen.getByText("community.detailsRequired")).toBeTruthy();
    fireEvent.changeText(screen.getByLabelText("community.details"), "Spam link");
    expect(screen.queryByText("community.detailsRequired")).toBeNull();
  });

  // Send stays pinned above the keyboard while the details are typed (QM4-9).
  it("pins send and cancel in the sheet footer while reporting, and only then", () => {
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    openMenu();
    expect(screen.queryByTestId("sheet-footer")).toBeNull();
    fireEvent.press(screen.getByText("community.report"));

    const footer = within(screen.getByTestId("sheet-footer"));
    expect(footer.getByText("community.send")).toBeTruthy();
    expect(footer.getByText("community.cancel")).toBeTruthy();
  });

  it("returns to the option list when the report is cancelled", () => {
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    openMenu();
    fireEvent.press(screen.getByText("community.report"));
    fireEvent.press(screen.getByText("community.cancel"));

    expect(screen.queryByLabelText("community.details")).toBeNull();
    expect(screen.getByText("community.reportUser")).toBeTruthy();
    fireEvent.press(screen.getByText("community.cancel"));
    expect(mockDismiss).toHaveBeenCalledTimes(1);
    expect(mockState.report.mutateAsync).not.toHaveBeenCalled();
  });

  it("dismisses the sheet before confirming a block, then blocks and reports the outcome", () => {
    const alert = jest.spyOn(Alert, "alert").mockImplementation(() => {});
    render(<CommunityActions variant="menu" targetType="REVIEW" targetId="review" authorId="author" />);
    openMenu();
    fireEvent.press(screen.getByText("community.block"));

    expect(mockDismiss).toHaveBeenCalledTimes(1);
    expect(mockDismiss.mock.invocationCallOrder[0]).toBeLessThan(alert.mock.invocationCallOrder[0]!);
    expect(mockState.block.mutate).not.toHaveBeenCalled();
    const buttons = alert.mock.calls[0]![2]!;
    expect(buttons[0]!.style).toBe("cancel");
    buttons[1]!.onPress?.();

    expect(mockState.block.mutate).toHaveBeenCalledWith("author", expect.any(Object));
    const callbacks = mockState.block.mutate.mock.calls[0]![1] as {
      onSuccess: () => void;
      onError: (error: unknown) => void;
    };
    callbacks.onSuccess();
    expect(mockSuccess).toHaveBeenCalledWith("community.blocked");
    callbacks.onError({ status: 422, code: "SELF_BLOCK" });
    expect(mockError).toHaveBeenCalledWith("community.errors.selfBlock");
    alert.mockRestore();
  });
});

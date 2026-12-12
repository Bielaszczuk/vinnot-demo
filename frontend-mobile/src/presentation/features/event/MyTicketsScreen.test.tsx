import { fireEvent, render, screen } from "@testing-library/react-native";
import type { EventTicket } from "@/domain/event/eventTicket";
import { Image } from "expo-image";
import { MyTicketDetailsScreen, MyTicketsScreen } from "./MyTicketsScreen";
import { illustrations } from "@/shared/illustrations";

const mockRefetch = jest.fn();
const mockPush = jest.fn();
const mockDismissTo = jest.fn();
let mockList: Record<string, unknown> = {};
let mockDetail: Record<string, unknown> = {};
jest.mock("expo-router", () => ({
  useRouter: () => ({ push: mockPush, dismissTo: mockDismissTo }),
  useLocalSearchParams: () => ({ id: "ticket" }),
}));
jest.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: "en" } }),
}));
jest.mock("@/presentation/hooks/queries/event/useMyTickets", () => ({
  useMyTickets: () => mockList,
  useMyTicket: () => mockDetail,
}));
const mockPay = jest.fn();
const mockPayment = { enabled: true, pending: false, pay: mockPay };
jest.mock("@/presentation/hooks/useRegistrationPayment", () => ({ useRegistrationPayment: () => mockPayment }));
jest.mock("@/presentation/components/layout", () => ({ AppHeader: () => null }));
jest.mock("@/presentation/components/features/media/CoverImage", () => ({ CoverImage: () => null }));
jest.mock("@/presentation/components/ui/Button", () => {
  const { Pressable, Text } = jest.requireActual("react-native");
  return {
    Button: ({ children, onPress }: { children: string; onPress?: () => void }) => (
      <Pressable onPress={onPress}><Text>{children}</Text></Pressable>
    ),
  };
});

const ticket = { id: "ticket-123456789012", eventId: "event", title: "Tasting", description: null,
  imageUrl: null, eventStatus: "PUBLISHED", startDate: new Date("2030-01-01T20:00:00Z"),
  endDate: new Date("2030-01-01T22:00:00Z"), locationName: null, locationAddress: null,
  locationCity: null, contactEmail: null, contactPhone: null, status: "AWAITING_ATTENDEE_CONFIRMATION",
  paymentStatus: "NOT_REQUIRED", attendeeCount: 1, totalAmount: 0, currency: "ARS", expiresAt: null } as EventTicket;

beforeEach(() => {
  mockRefetch.mockReset();
  mockPay.mockReset();
  mockPayment.enabled = true;
  mockList = { currentData: { tickets: [ticket], totalPages: 1 }, refetch: mockRefetch };
  mockDetail = { currentData: ticket, refetch: mockRefetch };
});

describe("my tickets status labels", () => {
  it("uses the attendee wording in the list and the detail", () => {
    render(<MyTicketsScreen />);
    expect(screen.getByText("events.registration.statuses.AWAITING_ATTENDEE_CONFIRMATION")).toBeTruthy();
    render(<MyTicketDetailsScreen />);
    expect(screen.queryByText("events.registrationManager.statuses.AWAITING_ATTENDEE_CONFIRMATION")).toBeNull();
  });
});

describe("my tickets load errors", () => {
  it("offers a retry when the list fails to load", () => {
    mockList = { isError: true, refetch: mockRefetch };
    render(<MyTicketsScreen />);
    expect(screen.getByText("tickets.error")).toBeTruthy();
    fireEvent.press(screen.getByText("common.retry"));
    expect(mockRefetch).toHaveBeenCalledTimes(1);
  });
  it("shows a retryable error instead of not found when the ticket fails to load", () => {
    mockDetail = { isError: true, error: { status: 500, message: "boom" }, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.getByText("tickets.detailError")).toBeTruthy();
    expect(screen.queryByText("tickets.unavailable")).toBeNull();
    fireEvent.press(screen.getByText("common.retry"));
    expect(mockRefetch).toHaveBeenCalledTimes(1);
  });
  it.each([
    ["a 404 response", { isError: true, error: { status: 404, message: "missing" } }],
    ["an empty response", { currentData: undefined }],
  ])("keeps the not found message for %s", (_case, state) => {
    mockDetail = { ...state, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.getByText("tickets.unavailable")).toBeTruthy();
    expect(screen.queryByText("common.retry")).toBeNull();
  });
  it("draws the list and detail load errors with the illustration of the failure", () => {
    mockList = { isError: true, error: { code: "NETWORK_ERROR" }, refetch: mockRefetch };
    render(<MyTicketsScreen />);
    expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.offline);
    expect(screen.getByRole("header", { name: "tickets.error" })).toBeTruthy();
    screen.unmount();
    mockDetail = { isError: true, error: { status: 500 }, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.server);
  });
  it("draws a missing ticket with the not found illustration and leads back to the tickets", () => {
    mockDetail = { isError: true, error: { status: 404 }, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.notFound);
    expect(screen.getByRole("header", { name: "tickets.unavailable" })).toBeTruthy();
    fireEvent.press(screen.getByText("tickets.title"));
    expect(mockDismissTo).toHaveBeenCalledWith("/my-tickets");
  });
});

describe("ticket awaiting payment", () => {
  const unpaid = { ...ticket, status: "AWAITING_PAYMENT", paymentStatus: "PENDING", totalAmount: 1000, lastPaymentAttemptStatus: null } as EventTicket;

  it("pays again with Mercado Pago from the ticket when the checkout did not finish", () => {
    mockDetail = { currentData: unpaid, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.getByText("tickets.paymentNotCompleted")).toBeTruthy();
    expect(screen.getByText("events.registration.statuses.AWAITING_PAYMENT")).toBeTruthy();
    expect(screen.getByText(/^events\.registrationManager\.paymentStatuses\.PENDING ·/)).toBeTruthy();
    fireEvent.press(screen.getByText("eventBooking.payNow"));
    expect(mockPay).toHaveBeenCalledWith("event", "ticket-123456789012");
    expect(mockPush).not.toHaveBeenCalled();
  });

  it.each(["REJECTED", "CANCELLED"] as const)("says the last %s payment attempt instead of pending and keeps the payment", (attempt) => {
    mockDetail = { currentData: { ...unpaid, lastPaymentAttemptStatus: attempt }, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.getAllByText(`events.registration.paymentAttempt.${attempt}`)).toHaveLength(1);
    expect(screen.getByText(new RegExp(`^events\\.registration\\.paymentAttempt\\.${attempt} ·`))).toBeTruthy();
    expect(screen.queryByText("events.registration.statuses.AWAITING_PAYMENT")).toBeNull();
    fireEvent.press(screen.getByText("eventBooking.payNow"));
    expect(mockPay).toHaveBeenCalledWith("event", "ticket-123456789012");
  });

  it("says a declined payment in the ticket list", () => {
    mockList = { currentData: { tickets: [{ ...unpaid, lastPaymentAttemptStatus: "REJECTED" }], totalPages: 1 }, refetch: mockRefetch };
    render(<MyTicketsScreen />);
    expect(screen.getByText("events.registration.paymentAttempt.REJECTED")).toBeTruthy();
    expect(screen.queryByText("events.registration.statuses.AWAITING_PAYMENT")).toBeNull();
  });

  it("offers no payment for a free ticket, a cancelled event, nor while payments are off", () => {
    const view = render(<MyTicketDetailsScreen />);
    expect(screen.queryByText("eventBooking.payNow")).toBeNull();
    view.unmount();
    mockDetail = { currentData: { ...unpaid, eventStatus: "CANCELLED" }, refetch: mockRefetch };
    const cancelled = render(<MyTicketDetailsScreen />);
    expect(screen.queryByText("eventBooking.payNow")).toBeNull();
    cancelled.unmount();
    mockPayment.enabled = false;
    mockDetail = { currentData: unpaid, refetch: mockRefetch };
    render(<MyTicketDetailsScreen />);
    expect(screen.queryByText("eventBooking.payNow")).toBeNull();
    expect(screen.queryByText("tickets.paymentNotCompleted")).toBeNull();
  });
});

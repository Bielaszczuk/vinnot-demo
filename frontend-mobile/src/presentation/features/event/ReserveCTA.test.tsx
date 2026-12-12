import { render, screen } from "@testing-library/react-native";
import type { Event, EventRegistration } from "@/domain/event/event.types";
import { ReserveCTA } from "./ReserveCTA";

jest.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: "en" } }),
}));
jest.mock("lucide-react-native", () => {
  const { Text } = jest.requireActual("react-native");
  return new Proxy({}, { get: (_target, name: string) => () => <Text>{`icon:${name}`}</Text> });
});
jest.mock("@/presentation/components/ui/Card", () => ({
  Card: ({ children }: { children: React.ReactNode }) => children,
}));
jest.mock("@/presentation/components/ui/Button", () => {
  const { Text } = jest.requireActual("react-native");
  return {
    Button: ({ children, disabled }: { children: string; disabled?: boolean }) => (
      <Text accessibilityState={{ disabled: !!disabled }}>{children}</Text>
    ),
  };
});

const event = (overrides: Partial<Event> = {}) =>
  ({
    id: "event",
    price: null,
    startDate: new Date("2030-01-01T20:00:00Z"),
    location: { name: "Venue", city: "Mendoza", address: "" },
    currentAttendees: 2,
    heldAttendees: 0,
    maxAttendees: 20,
    availableSpots: 18,
    status: "PUBLISHED",
    isAvailable: true,
    ...overrides,
  }) as Event;
const registration = (status: EventRegistration["status"]) =>
  ({ status, attendeeCount: 1, expiresAt: null, organizerNote: null, contactActionUrl: null,
    totalAmount: 0, paymentStatus: "NOT_REQUIRED" }) as unknown as EventRegistration;

it("formats the event price with its currency", () => {
  render(<ReserveCTA event={event({ price: 12000, registration: { currency: "ARS" } } as Partial<Event>)} onReserve={jest.fn()} />);
  const expected = new Intl.NumberFormat("en", { style: "currency", currency: "ARS" }).format(12000).replace(/\s+/g, " ");
  expect(screen.getByText(expected)).toBeTruthy();
});

describe("ReserveCTA availability", () => {
  it("keeps the register action for open events", () => {
    render(<ReserveCTA event={event()} onReserve={jest.fn()} />);
    expect(screen.getByText("events.register")).toBeTruthy();
  });
  it("shows sold out only when capacity is full", () => {
    render(<ReserveCTA event={event({ availableSpots: 0, isAvailable: false })} onReserve={jest.fn()} />);
    expect(screen.getByText("events.soldOut")).toBeDisabled();
  });
  it("shows closed registration when the event is unavailable with spots left", () => {
    render(<ReserveCTA event={event({ isAvailable: false })} onReserve={jest.fn()} />);
    expect(screen.getByText("events.registrationClosed")).toBeDisabled();
    expect(screen.queryByText("events.soldOut")).toBeNull();
  });
});

describe("ReserveCTA registration status icon", () => {
  it.each([
    ["CONFIRMED", "icon:CircleCheck"],
    ["REQUESTED", "icon:Clock3"],
    ["WAITLISTED", "icon:Clock3"],
    ["REJECTED", "icon:CircleX"],
    ["CANCELLED", "icon:CircleX"],
  ] as const)("uses a %s icon matching the status", (status, icon) => {
    render(<ReserveCTA event={event()} registration={registration(status)} onReserve={jest.fn()} />);
    expect(screen.getByText(icon)).toBeTruthy();
    if (icon !== "icon:CircleCheck") expect(screen.queryByText("icon:CircleCheck")).toBeNull();
  });
});

describe("ReserveCTA for a cancelled event", () => {
  it("says the organizer cancelled it and does not offer to sign up again", () => {
    render(<ReserveCTA event={event({ status: "CANCELLED", isAvailable: false })} registration={registration("CANCELLED")} onReserve={jest.fn()} />);
    expect(screen.getByText("events.cancelledNotice")).toBeTruthy();
    expect(screen.queryByText("eventBooking.registerAgain")).toBeNull();
  });
  it("draws the cancelled event illustration only for a cancelled event", () => {
    const { Image } = jest.requireActual("expo-image");
    const { illustrations } = jest.requireActual("@/shared/illustrations");
    render(<ReserveCTA event={event({ status: "CANCELLED", isAvailable: false })} onReserve={jest.fn()} />);
    expect(screen.UNSAFE_getByType(Image).props.source).toBe(illustrations.eventCancelled);
    screen.unmount();
    render(<ReserveCTA event={event()} onReserve={jest.fn()} />);
    expect(screen.UNSAFE_queryByType(Image)).toBeNull();
  });
  it("still offers to sign up again after a cancelled registration while the event is open", () => {
    render(<ReserveCTA event={event()} registration={registration("CANCELLED")} onReserve={jest.fn()} />);
    expect(screen.getByText("eventBooking.registerAgain")).toBeTruthy();
    expect(screen.queryByText("events.cancelledNotice")).toBeNull();
  });
});

describe("ReserveCTA capacity with held spots (#556)", () => {
  it("counts held spots as taken and explains a sold out event whose spots are held", () => {
    render(<ReserveCTA event={event({ maxAttendees: 2, currentAttendees: 0, heldAttendees: 2, availableSpots: 0, isAvailable: false })}
      registration={registration("CANCELLED")} onReserve={jest.fn()} />);
    expect(screen.getByText("events.attendeeCount")).toBeTruthy();
    expect(screen.getByText("100%")).toBeTruthy();
    expect(screen.getByText("events.heldSpots")).toBeTruthy();
    expect(screen.getByText("events.soldOutByHolds")).toBeTruthy();
    expect(screen.getByText("eventBooking.registerAgain")).toBeDisabled();
  });

  it("says a completed event has ended instead of only closing registration", () => {
    render(<ReserveCTA event={event({ status: "COMPLETED", isAvailable: false, heldAttendees: 0 })} onReserve={jest.fn()} />);
    expect(screen.getByText("events.endedNotice")).toBeTruthy();
    expect(screen.getByText("events.ended")).toBeDisabled();
    expect(screen.queryByText("events.registrationClosed")).toBeNull();
  });
});

describe("ReserveCTA registration actions (#556)", () => {
  it("does not offer to cancel a paid confirmed ticket and says to contact the organizer", () => {
    const paid = { ...registration("CONFIRMED"), externallyManagedPayment: true, paymentStatus: "APPROVED", totalAmount: 1000 } as EventRegistration;
    render(<ReserveCTA event={event({ heldAttendees: 0 })} registration={paid} onReserve={jest.fn()} />);
    expect(screen.queryByText("events.registration.cancelRegistration")).toBeNull();
    expect(screen.getByText("events.registration.paidRequiresOrganizer")).toBeTruthy();
  });

  it("still offers to cancel a free confirmed registration", () => {
    render(<ReserveCTA event={event({ heldAttendees: 0 })} registration={registration("CONFIRMED")} onReserve={jest.fn()} />);
    expect(screen.getByText("events.registration.cancelRegistration")).toBeTruthy();
  });

  it("shows the organizer's preset reason translated for the registration status", () => {
    const rejected = { ...registration("REJECTED"), organizerNoteCode: "EVENT_FULL" } as EventRegistration;
    render(<ReserveCTA event={event({ heldAttendees: 0 })} registration={rejected} onReserve={jest.fn()} />);
    expect(screen.getByText("events.registrationManager.reasons.REJECT.EVENT_FULL")).toBeTruthy();
  });
});

describe("declined payment attempt", () => {
  const unpaid = (lastPaymentAttemptStatus: string | null) =>
    ({ ...registration("AWAITING_PAYMENT"), paymentStatus: "PENDING", totalAmount: 1000, lastPaymentAttemptStatus }) as unknown as EventRegistration;

  it("says the last payment attempt was declined on the registration card and keeps Pay with Mercado Pago", () => {
    render(<ReserveCTA event={event({ price: 1000 })} registration={unpaid("REJECTED")} onReserve={jest.fn()} onPayNow={jest.fn()} />);
    expect(screen.getByText(/events\.registration\.paymentAttempt\.REJECTED/)).toBeTruthy();
    expect(screen.queryByText(/events\.registration\.statuses\.AWAITING_PAYMENT/)).toBeNull();
    expect(screen.getByText("eventBooking.payNow")).toBeTruthy();
  });

  it("keeps the awaiting payment status without a declined attempt", () => {
    render(<ReserveCTA event={event({ price: 1000 })} registration={unpaid(null)} onReserve={jest.fn()} onPayNow={jest.fn()} />);
    expect(screen.getByText(/events\.registration\.statuses\.AWAITING_PAYMENT/)).toBeTruthy();
  });
});

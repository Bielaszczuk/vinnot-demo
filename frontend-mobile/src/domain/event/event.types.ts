/**
 * Event domain types.
 * @contract: keep in sync with frontend-react/src/domain/event/event.types.ts
 */

export interface Event {
  id: string;
  title: string;
  description: string;
  type: EventType;
  startDate: Date;
  endDate: Date;
  location: EventLocation;
  organizer: EventOrganizer;
  imageUrl: string | null;
  mapEmbedUrl: string | null;
  price: number | null;
  maxAttendees: number | null;
  currentAttendees: number;
  heldAttendees: number;
  availableSpots: number | null;
  registration: EventRegistrationSettings;
  tags: string[];
  status: EventStatus;
  distanceKm: number | null;
  isAvailable: boolean;
  /** Whether the event has a public page; only event details carry it. */
  publiclyVisible?: boolean;
  createdAt: Date;
  updatedAt: Date;
}

export type EventType =
  | "TASTING"
  | "FESTIVAL"
  | "TOUR"
  | "WORKSHOP"
  | "CLASS"
  | "DINNER"
  | "PAIRING"
  | "COMPETITION"
  | "FAIR"
  | "HARVEST"
  | "OTHER";

export type EventStatus =
  | "DRAFT"
  | "PUBLISHED"
  | "CANCELLED"
  | "COMPLETED"
  | "POSTPONED"
  | "SOLD_OUT";

export interface EventLocation {
  name: string;
  address: string;
  city: string;
  region: string;
  country: string;
  latitude: number | null;
  longitude: number | null;
}

export interface EventOrganizer {
  id: string;
  name: string;
  email: string;
  phone: string | null;
  website?: string | null;
}

export interface EventFilter {
  search?: string;
  type?: EventType | EventType[];
  city?: string;
  region?: string;
  country?: string;
  startDate?: Date;
  endDate?: Date;
  minPrice?: number;
  maxPrice?: number;
  status?: EventStatus;
  latitude?: number;
  longitude?: number;
  radiusKm?: number;
  sortBy?: "date" | "price" | "popularity";
  sortOrder?: "asc" | "desc";
}

export type EventApprovalMode = "MANUAL" | "AUTOMATIC";
export type EventRegistrationStatus =
  | "REQUESTED"
  | "AWAITING_PAYMENT"
  | "AWAITING_ATTENDEE_CONFIRMATION"
  | "CONFIRMED"
  | "WAITLISTED"
  | "REJECTED"
  | "CANCELLED"
  | "EXPIRED";

export type EventPaymentStatus =
  | "NOT_REQUIRED"
  | "PENDING"
  | "REPORTED"
  | "APPROVED"
  | "REJECTED"
  | "PAY_AT_VENUE"
  | "REFUNDED";

/**
 * Mercado Pago status of the latest payment observed for a registration; a declined card leaves the registration
 * awaiting payment with `REJECTED` here.
 */
export type EventPaymentAttemptStatus =
  | "PENDING"
  | "APPROVED"
  | "REJECTED"
  | "CANCELLED"
  | "REFUNDED"
  | "CHARGED_BACK"
  | "IN_MEDIATION";

export type EventPaymentMethod = "FREE" | "TRANSFER" | "QR" | "CASH" | "MERCADO_PAGO";
export type EventRegistrationAction =
  | "APPROVE"
  | "REJECT"
  | "WAITLIST"
  | "APPROVE_PAYMENT"
  | "CONFIRM_PAY_AT_VENUE";

export interface EventRegistrationSettings {
  currency: string;
  deadline: Date | null;
  maxTicketsPerRegistration: number;
  approvalMode: EventApprovalMode;
  attendeeConfirmationRequired: boolean;
  holdMinutes: number;
  paymentAlias: string | null;
  paymentQrUrl: string | null;
  paymentInstructions: string | null;
}

export interface EventRegistration {
  id: string;
  eventId: string;
  userId: string;
  attendeeCount: number;
  contactName: string | null;
  contactEmail: string | null;
  contactPhone: string | null;
  note: string | null;
  companionNames: string[];
  status: EventRegistrationStatus;
  paymentStatus: EventPaymentStatus;
  paymentMethod: EventPaymentMethod | null;
  totalAmount: number | null;
  currency: string;
  organizerNote: string | null;
  organizerNoteCode?: string | null;
  expiresAt: Date | null;
  approvedAt: Date | null;
  confirmedAt: Date | null;
  rejectedAt: Date | null;
  cancelledAt: Date | null;
  createdAt: Date;
  updatedAt: Date;
  externallyManagedPayment?: boolean;
  contactActionUrl: string | null;
  /** Status of the latest observed payment; null when none was observed. */
  lastPaymentAttemptStatus: EventPaymentAttemptStatus | null;
}

export interface RegisterForEventInput {
  saveContactPhone?: boolean;
  notificationLanguage?: "es" | "en";
  attendeeCount: number;
  contactName?: string;
  contactEmail?: string;
  contactPhone?: string;
  note?: string;
  companionNames?: string[];
  paymentMethod?: EventPaymentMethod;
}

export interface EventDiscoveryResult {
  radiusKm: number;
  nearbyEventsFound: boolean;
  message: string | null;
  nearbyEvents: Event[];
  otherEvents: Event[];
  pagination: {
    pageNumber: number;
    pageSize: number;
    totalItems: number;
    totalPages: number;
    hasNext: boolean;
    hasPrevious: boolean;
  };
}

/**
 * Event domain mappers.
 * @contract: keep in sync with frontend-react/src/domain/event/event.mappers.ts
 */
import type {
  Event,
  EventPaymentAttemptStatus,
  EventRegistration,
  EventStatus,
  EventType,
} from "./event.types";

type EventSummaryInput = {
  id: string;
  title: string;
  type?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  locationName?: string | null;
  locationCity?: string | null;
  locationRegion?: string | null;
  locationCountry?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  organizerId?: string | null;
  organizerName?: string | null;
  imageUrl?: string | null;
  mapEmbedUrl?: string | null;
  price?: number | null;
  maxAttendees?: number | null;
  currentAttendees?: number | null;
  availableSpots?: number | null;
  status?: string | null;
  distanceKm?: number | null;
  heldAttendees?: number | null;
};

type EventDetailsInput = EventSummaryInput & {
  description?: string | null;
  locationAddress?: string | null;
  contactEmail?: string | null;
  contactPhone?: string | null;
  websiteUrl?: string | null;
  createdAt?: string | null;
  updatedAt?: string | null;
  currency?: string | null;
  registrationDeadline?: string | null;
  maxTicketsPerRegistration?: number | null;
  approvalMode?: "MANUAL" | "AUTOMATIC" | null;
  attendeeConfirmationRequired?: boolean | null;
  registrationHoldMinutes?: number | null;
  paymentAlias?: string | null;
  paymentQrUrl?: string | null;
  paymentInstructions?: string | null;
  isAvailable?: boolean | null;
  publiclyVisible?: boolean | null;
};

type EventRegistrationInput = {
  id: string;
  eventId: string;
  userId: string;
  attendeeCount: number;
  contactName?: string | null;
  contactEmail?: string | null;
  contactPhone?: string | null;
  note?: string | null;
  companionNames?: string[] | null;
  status: EventRegistration["status"];
  paymentStatus: EventRegistration["paymentStatus"];
  paymentMethod?: EventRegistration["paymentMethod"];
  totalAmount?: number | null;
  currency: string;
  organizerNote?: string | null;
  organizerNoteCode?: string | null;
  expiresAt?: string | null;
  approvedAt?: string | null;
  confirmedAt?: string | null;
  rejectedAt?: string | null;
  cancelledAt?: string | null;
  createdAt: string;
  updatedAt: string;
  externallyManagedPayment?: boolean;
  contactActionUrl?: string | null;
  lastPaymentAttemptStatus?: string | null;
};

const PAYMENT_ATTEMPT_STATUSES: readonly EventPaymentAttemptStatus[] = [
  "PENDING", "APPROVED", "REJECTED", "CANCELLED", "REFUNDED", "CHARGED_BACK", "IN_MEDIATION",
];

/** The latest payment attempt status the backend reports; an absent or unknown value means none was observed. */
export function toPaymentAttemptStatus(value: string | null | undefined): EventPaymentAttemptStatus | null {
  return PAYMENT_ATTEMPT_STATUSES.find((status) => status === value) ?? null;
}

function normalizeEventType(value: string | null | undefined): EventType {
  if (!value) return "OTHER";
  return value.toUpperCase() as EventType;
}

function normalizeEventStatus(value: string | null | undefined): EventStatus {
  if (!value) return "DRAFT";
  return value.toUpperCase() as EventStatus;
}

export function mapEventSummaryFromDto(dto: EventSummaryInput): Event {
  return {
    id: dto.id,
    title: dto.title,
    description: "",
    type: normalizeEventType(dto.type),
    startDate: dto.startDate ? new Date(dto.startDate) : new Date(),
    endDate: dto.endDate ? new Date(dto.endDate) : new Date(),
    location: {
      name: dto.locationName ?? "",
      address: "",
      city: dto.locationCity ?? "",
      region: dto.locationRegion ?? "",
      country: dto.locationCountry ?? "",
      latitude: dto.latitude ?? null,
      longitude: dto.longitude ?? null,
    },
    organizer: {
      id: dto.organizerId ?? "",
      name: dto.organizerName ?? "",
      email: "",
      phone: null,
      website: null,
    },
    imageUrl: dto.imageUrl ?? null,
    mapEmbedUrl: dto.mapEmbedUrl ?? null,
    price: dto.price ? Number(dto.price) : null,
    maxAttendees: dto.maxAttendees ?? null,
    currentAttendees: dto.currentAttendees ?? 0,
    heldAttendees: dto.heldAttendees ?? 0,
    availableSpots: dto.availableSpots ?? null,
    registration: defaultRegistrationSettings(),
    tags: [],
    status: normalizeEventStatus(dto.status),
    distanceKm: dto.distanceKm ?? null,
    isAvailable: (dto.availableSpots ?? 1) > 0,
    createdAt: new Date(),
    updatedAt: new Date(),
  };
}

export function mapEventFromDto(dto: EventDetailsInput): Event {
  return {
    id: dto.id,
    title: dto.title,
    description: dto.description ?? "",
    type: normalizeEventType(dto.type),
    startDate: dto.startDate ? new Date(dto.startDate) : new Date(),
    endDate: dto.endDate ? new Date(dto.endDate) : new Date(),
    location: {
      name: dto.locationName ?? "",
      address: dto.locationAddress ?? "",
      city: dto.locationCity ?? "",
      region: dto.locationRegion ?? "",
      country: dto.locationCountry ?? "",
      latitude: dto.latitude ?? null,
      longitude: dto.longitude ?? null,
    },
    organizer: {
      id: dto.organizerId ?? "",
      name: dto.organizerName ?? "",
      email: dto.contactEmail ?? "",
      phone: dto.contactPhone ?? null,
      website: dto.websiteUrl ?? null,
    },
    imageUrl: dto.imageUrl ?? null,
    mapEmbedUrl: dto.mapEmbedUrl ?? null,
    price: dto.price ? Number(dto.price) : null,
    maxAttendees: dto.maxAttendees ?? null,
    currentAttendees: dto.currentAttendees ?? 0,
    heldAttendees: dto.heldAttendees ?? 0,
    availableSpots: dto.availableSpots ?? null,
    registration: {
      currency: dto.currency ?? "ARS",
      deadline: toNullableDate(dto.registrationDeadline),
      maxTicketsPerRegistration: dto.maxTicketsPerRegistration ?? 6,
      approvalMode: dto.approvalMode ?? "MANUAL",
      attendeeConfirmationRequired: dto.attendeeConfirmationRequired ?? true,
      holdMinutes: dto.registrationHoldMinutes ?? 1440,
      paymentAlias: dto.paymentAlias ?? null,
      paymentQrUrl: dto.paymentQrUrl ?? null,
      paymentInstructions: dto.paymentInstructions ?? null,
    },
    tags: [],
    status: normalizeEventStatus(dto.status),
    distanceKm: dto.distanceKm ?? null,
    isAvailable: dto.isAvailable ?? (dto.availableSpots ?? 1) > 0,
    ...(typeof dto.publiclyVisible === "boolean" ? { publiclyVisible: dto.publiclyVisible } : {}),
    createdAt: dto.createdAt ? new Date(dto.createdAt) : new Date(),
    updatedAt: dto.updatedAt ? new Date(dto.updatedAt) : new Date(),
  };
}

export function mapEventRegistrationFromDto(
  dto: EventRegistrationInput,
): EventRegistration {
  return {
    id: dto.id,
    eventId: dto.eventId,
    userId: dto.userId,
    attendeeCount: dto.attendeeCount,
    contactName: dto.contactName ?? null,
    contactEmail: dto.contactEmail ?? null,
    contactPhone: dto.contactPhone ?? null,
    note: dto.note ?? null,
    companionNames: dto.companionNames ?? [],
    status: dto.status,
    paymentStatus: dto.paymentStatus,
    paymentMethod: dto.paymentMethod ?? null,
    totalAmount: dto.totalAmount ?? null,
    currency: dto.currency,
    organizerNote: dto.organizerNote ?? null,
    organizerNoteCode: dto.organizerNoteCode ?? null,
    expiresAt: toNullableDate(dto.expiresAt),
    approvedAt: toNullableDate(dto.approvedAt),
    confirmedAt: toNullableDate(dto.confirmedAt),
    rejectedAt: toNullableDate(dto.rejectedAt),
    cancelledAt: toNullableDate(dto.cancelledAt),
    createdAt: new Date(dto.createdAt),
    updatedAt: new Date(dto.updatedAt),
    externallyManagedPayment: dto.externallyManagedPayment ?? false,
    contactActionUrl: dto.contactActionUrl ?? null,
    lastPaymentAttemptStatus: toPaymentAttemptStatus(dto.lastPaymentAttemptStatus),
  };
}

function defaultRegistrationSettings(): Event["registration"] {
  return {
    currency: "ARS",
    deadline: null,
    maxTicketsPerRegistration: 6,
    approvalMode: "MANUAL",
    attendeeConfirmationRequired: true,
    holdMinutes: 1440,
    paymentAlias: null,
    paymentQrUrl: null,
    paymentInstructions: null,
  };
}

function toNullableDate(value?: string | null): Date | null {
  return value ? new Date(value) : null;
}

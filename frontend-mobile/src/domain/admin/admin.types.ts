import type { BadgeTier } from "@/domain/points/badgeTiers";
import type { GrapeShare } from "@/domain/wine/grapeComposition";
/**
 * Admin domain types.
 * @contract: keep in sync with frontend-react/src/domain/admin/admin.types.ts
 */

export interface AdminStats {
  /** Null for moderators: member counts are for administrators only. */
  users: number | null;
  wines: number;
  events: number;
  routes: number;
  reviews: number;
  wineries: number;
  activeUsers: number | null;
  publishedEvents: number | null;
  publishedRoutes: number | null;
}

export interface AdminWine {
  id: string;
  name: string;
  vintage: number | null;
  wineType: string;
  wineryId: string;
  wineryName: string;
  region: string;
  country: string;
  style: string | null;
  grapes: string[];
  /** Each grape with its share when known; null when the wine has no composition (#568). */
  grapeComposition?: GrapeShare[] | null;
  /** Altitude of the wine's own vineyards in meters; a single altitude has min = max (#568). */
  vineyardAltitudeMinMeters?: number | null;
  vineyardAltitudeMaxMeters?: number | null;
  allergens: string[];
  alcoholContent: number | null;
  descriptionEn: string | null;
  descriptionEs: string | null;
  imageUrl: string | null;
  priceMin: number | null;
  priceMax: number | null;
  ratingAverage: number | null;
  isFeatured: boolean;
  isActive: boolean;
  createdAt: string;
  acidityScore: number | null;
  tanninScore: number | null;
  bodyScore: number | null;
  sweetnessScore: number | null;
}

export interface AdminWinePayload {
  name: string;
  wineType: string;
  wineryId: string;
  vintage?: number | null;
  style?: string | null;
  grapes?: string[];
  /** When present it also sets `grapes` on the backend; null leaves the wine without a composition. */
  grapeComposition?: GrapeShare[] | null;
  vineyardAltitudeMinMeters?: number | null;
  vineyardAltitudeMaxMeters?: number | null;
  allergens?: string[];
  alcoholContent?: number | null;
  descriptionEn?: string | null;
  descriptionEs?: string | null;
  imageUrl?: string | null;
  priceMin?: number | null;
  priceMax?: number | null;
  isFeatured?: boolean;
  isActive?: boolean;
  acidityScore?: number | null;
  tanninScore?: number | null;
  bodyScore?: number | null;
  sweetnessScore?: number | null;
}

export interface AdminWinery {
  id: string;
  name: string;
  countryName: string | null;
  countryId: string | null;
  regionName: string | null;
  regionId: string | null;
  subregion: string | null;
  description: string | null;
  descriptionEs: string | null;
  descriptionEn: string | null;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  email: string | null;
  phone: string | null;
  website: string | null;
  logoUrl: string | null;
  imageUrl: string | null;
  establishedYear: number | null;
  winesCount: number;
  createdAt: string;
}

export interface AdminWineryPayload {
  name: string;
  countryId: string;
  regionId?: string | null;
  subregion?: string | null;
  descriptionEs?: string | null;
  descriptionEn?: string | null;
  address?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  email?: string | null;
  phone?: string | null;
  website?: string | null;
  logoUrl?: string | null;
  imageUrl?: string | null;
  establishedYear?: number | null;
}

export interface AdminEvent {
  id: string;
  title: string;
  description: string | null;
  type: string;
  startDate: string;
  endDate: string;
  locationName: string | null;
  locationAddress: string | null;
  locationCity: string | null;
  locationRegion: string | null;
  locationCountry: string | null;
  latitude: number | null;
  longitude: number | null;
  price: number | null;
  maxAttendees: number | null;
  currency: string;
  registrationDeadline: string | null;
  maxTicketsPerRegistration: number;
  approvalMode: "MANUAL" | "AUTOMATIC";
  attendeeConfirmationRequired: boolean;
  registrationHoldMinutes: number;
  paymentAlias: string | null;
  paymentQrUrl: string | null;
  paymentInstructions: string | null;
  currentAttendees: number;
  status: string;
  imageUrl: string | null;
  organizerId: string;
  organizerType: string;
  contactEmail: string | null;
  contactPhone: string | null;
  websiteUrl: string | null;
  createdAt: string;
}

export interface AdminEventPayload {
  title: string;
  description?: string | null;
  type?: string;
  startDate: string;
  endDate: string;
  status?: string;
  locationName?: string | null;
  locationAddress?: string | null;
  locationCity?: string | null;
  locationRegion?: string | null;
  locationCountry?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  price?: number | null;
  maxAttendees?: number | null;
  currency?: string;
  registrationDeadline?: string | null;
  maxTicketsPerRegistration?: number;
  approvalMode?: "MANUAL" | "AUTOMATIC";
  attendeeConfirmationRequired?: boolean;
  registrationHoldMinutes?: number;
  paymentAlias?: string | null;
  paymentQrUrl?: string | null;
  paymentInstructions?: string | null;
  imageUrl?: string | null;
  contactEmail?: string | null;
  contactPhone?: string | null;
  websiteUrl?: string | null;
}

export interface AdminRouteStop {
  id?: string;
  name: string;
  description: string;
  type: string;
  address: string;
  latitude: number | null;
  longitude: number | null;
  stopOrder: number;
  estimatedDuration: number;
}

export interface AdminRoute {
  id: string;
  name: string;
  description: string | null;
  country: string;
  region: string | null;
  subregion: string | null;
  estimatedDuration: number | null;
  estimatedDays: number | null;
  totalDistance: number | null;
  difficulty: string | null;
  imageUrl: string | null;
  mapEmbedUrl: string | null;
  status: string;
  recommendedWineTypes: string[] | null;
  stops?: AdminRouteStop[];
  createdAt: string;
}

export interface AdminRoutePayload {
  name: string;
  description?: string | null;
  country: string;
  region?: string | null;
  subregion?: string | null;
  estimatedDuration?: number | null;
  estimatedDays?: number | null;
  totalDistance?: number | null;
  difficulty?: string | null;
  imageUrl?: string | null;
  mapEmbedUrl?: string | null;
  status?: string;
  recommendedWineTypes?: string[] | null;
  stops?: AdminRouteStop[] | null;
}

export interface AdminUser {
  id: string;
  username: string;
  email: string;
  name: string | null;
  /** Stored names, editable by an administrator; absent in older fixtures. */
  firstName?: string | null;
  lastName?: string | null;
  roles: string[];
  enabled: boolean;
  locked: boolean;
  lockReason: string | null;
  /** False while the account still waits for its email confirmation; absent in older fixtures. */
  emailVerified?: boolean;
  lastLoginAt: string | null;
  createdAt: string;
  points: number;
  badgeTier: BadgeTier | null;
  /** Profile photo; the mapper always sets it, older fixtures may omit it. */
  avatarUrl?: string | null;
}

export interface AdminReview {
  id: string;
  wineId: string;
  rating: number;
  title: string | null;
  comment: string | null;
  likesCount: number;
  isVerified: boolean;
  createdAt: string;
  reviewer: {
    id: string;
    username: string;
    displayName: string;
    avatarUrl: string | null;
    badgeTier: BadgeTier | null;
  } | null;
  wine: {
    id: string;
    name: string;
    vintage: number | null;
  } | null;
}

export interface AdminCountry {
  id: string;
  code: string;
  name: string;
}

export interface AdminRegion {
  id: string;
  name: string;
}

export interface AdminPaginatedResult<T> {
  items: T[];
  totalItems: number;
}

export type AdminWineSubmissionStatus =
  | "PENDING"
  | "APPROVED"
  | "DUPLICATE"
  | "REJECTED"
  | "NEEDS_REVIEW"
  | "CHANGES_REQUESTED";

export type AdminWineSubmissionDecision =
  | "APPROVE_NEW"
  | "MERGE_EXISTING"
  | "REJECT"
  | "REQUEST_CORRECTIONS";

export interface AdminWineSubmission {
  id: string;
  submittedBy: string;
  submittedByUsername: string | null;
  wineName: string;
  wineryName: string;
  wineType: string | null;
  vintage: number | null;
  grapes: string[];
  country: string | null;
  region: string | null;
  alcoholContent: number | null;
  notes: string | null;
  imageUrl: string | null;
  imageAvailable: boolean;
  status: AdminWineSubmissionStatus;
  reviewReason: string | null;
  /** Automatic review reason as a stable code (null when a moderator wrote the reason). */
  reasonCode: string | null;
  /** The moderator's preset decision reason (null for automatic or older decisions); with OTHER, `reviewReason` holds the note. */
  decisionReasonCode: string | null;
  reviewConfidence: number | null;
  matchedWineId: string | null;
  createdWineId: string | null;
  reviewedBy: string | null;
  reviewedAt: string | null;
  createdAt: string;
  updatedAt: string;
  wineryId: string | null;
  countryId: string | null;
  regionId: string | null;
  proposedGrapes: string[];
}

export interface AdminWineSubmissionDecisionInput {
  decision: AdminWineSubmissionDecision;
  /** A preset code valid for the decision (OTHER for all); the backend translates it for the submitter. */
  reasonCode: string;
  /** The moderator's own words, only with OTHER. */
  note?: string;
  targetWineId?: string;
  wineName?: string;
  wineryName?: string;
  wineType?: string;
  vintage?: number;
  grapes?: string[];
  country?: string;
  region?: string;
  alcoholContent?: number;
}

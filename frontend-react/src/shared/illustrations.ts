import forbidden from "./assets/illustrations/403.webp";
import notFound from "./assets/illustrations/404.webp";
import rateLimit from "./assets/illustrations/429.webp";
import server from "./assets/illustrations/500.webp";
import unavailable from "./assets/illustrations/503.webp";
import emptyCellar from "./assets/illustrations/emptycellar.webp";
import event from "./assets/illustrations/event.webp";
import legal from "./assets/illustrations/legal.webp";
import offline from "./assets/illustrations/noconection.webp";
import privacy from "./assets/illustrations/privacy.webp";
import route from "./assets/illustrations/routes.webp";
import timeout from "./assets/illustrations/timeout.webp";
import winery from "./assets/illustrations/winery.webp";
import noWines from "./assets/illustrations/nowines.webp";
import noTickets from "./assets/illustrations/notickets.webp";
import noReviews from "./assets/illustrations/noreviews.webp";
import community from "./assets/illustrations/community.webp";
import partnerEvents from "./assets/illustrations/partnerevents.webp";
import notifications from "./assets/illustrations/notifications.webp";
import updateRequired from "./assets/illustrations/updaterequired.webp";
import paymentNotCompleted from "./assets/illustrations/paymentnotcompleted.webp";
import cameraPermission from "./assets/illustrations/camerapermission.webp";
import sessionExpired from "./assets/illustrations/sessionexpired.webp";
import paymentConfirmed from "./assets/illustrations/paymentconfirmed.webp";
import refund from "./assets/illustrations/refund.webp";
import emailLetter from "./assets/illustrations/emailletter.webp";
import privateCellar from "./assets/illustrations/privatecellar.webp";
import aiProfileEmpty from "./assets/illustrations/aiprofileempty.webp";
import mapUnavailable from "./assets/illustrations/mapunavailable.webp";
import eventCancelled from "./assets/illustrations/eventcancelled.webp";

/** Bundler imports give every illustration an immutable, content-hashed CDN URL. */
export const illustrations = {
  forbidden,
  notFound,
  rateLimit,
  server,
  unavailable,
  emptyCellar,
  event,
  legal,
  offline,
  privacy,
  route,
  timeout,
  winery,
  noWines,
  noTickets,
  noReviews,
  community,
  partnerEvents,
  notifications,
  updateRequired,
  paymentNotCompleted,
  cameraPermission,
  sessionExpired,
  paymentConfirmed,
  refund,
  emailLetter,
  privateCellar,
  aiProfileEmpty,
  mapUnavailable,
  eventCancelled,
} as const;

export type IllustrationKey = keyof typeof illustrations;

/** Family B still lifes (and two error scenes) are square; every other illustration is a 4:3 scene. */
const squareIllustrations: ReadonlySet<IllustrationKey> = new Set<IllustrationKey>([
  "rateLimit",
  "timeout",
  "emptyCellar",
  "noWines",
  "noTickets",
  "noReviews",
  "community",
  "partnerEvents",
  "notifications",
  "paymentConfirmed",
  "refund",
  "emailLetter",
  "privateCellar",
  "aiProfileEmpty",
  "mapUnavailable",
  "eventCancelled",
]);

/** Width / height of an illustration, so layouts reserve its real box. */
export function illustrationAspectRatio(key: IllustrationKey): number {
  return squareIllustrations.has(key) ? 1 : 4 / 3;
}

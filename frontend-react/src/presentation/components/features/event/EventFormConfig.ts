import { validateEventDraft } from "@domain/event/eventEditor"
import { z } from 'zod'
import { toDatetimeLocal } from '@utils/dateTime'
import { EVENT_TYPES, type EventStatus } from '@domain/event/event.types'

const optionalNumber = (value: unknown) => value === "" || value == null ? null : value

export const createEventFormSchema = (translate: (key: string) => string) => z.object({
  title: z.string().trim(),
  pricingMode: z.enum(['FREE', 'PAID']).optional(),
  description: z.string().nullable(),
  type: z.enum(EVENT_TYPES),
  status: z.enum([
    'DRAFT', 'PUBLISHED', 'CANCELLED', 'COMPLETED', 'POSTPONED', 'SOLD_OUT',
  ] as const),
  startDate: z.string(),
  endDate: z.string(),
  locationName: z.string().nullable(),
  locationAddress: z.string().nullable(),
  locationCity: z.string().nullable(),
  locationRegion: z.string().nullable(),
  locationCountry: z.string().nullable(),
  latitude: z.preprocess(optionalNumber, z.coerce.number({ error: translate("eventEditor.validation.coordinates") }).nullable()),
  longitude: z.preprocess(optionalNumber, z.coerce.number({ error: translate("eventEditor.validation.coordinates") }).nullable()),
  price: z.preprocess(optionalNumber, z.coerce.number({ error: translate("eventEditor.validation.price") }).nullable()),
  maxAttendees: z.preprocess(optionalNumber, z.coerce.number({ error: translate("eventEditor.validation.maxAttendees") }).nullable()),
  currency: z.string().trim(),
  registrationDeadline: z.string().nullable(),
  maxTicketsPerRegistration: z.coerce.number({ error: translate("eventEditor.validation.maxTicketsPerRegistration") }),
  approvalMode: z.enum(['MANUAL', 'AUTOMATIC']),
  attendeeConfirmationRequired: z.boolean(),
  registrationHoldMinutes: z.coerce.number({ error: translate("eventEditor.validation.registrationHoldMinutes") }),
  paymentAlias: z.string().nullable(),
  paymentQrUrl: z.string().nullable(),
  paymentInstructions: z.string().nullable(),
  imageUrl: z.string().nullable(),
  contactEmail: z.string().nullable(),
  contactPhone: z.string().nullable(),
  websiteUrl: z.string().nullable(),
}).superRefine((data, context) => {
  for (const error of validateEventDraft(data)) {
    context.addIssue({ code: "custom", path: [error.field], message: translate(`eventEditor.validation.${error.code}`) })
  }

})

export const eventFormSchema = createEventFormSchema((key) => key)

export type EventFormData = z.infer<typeof eventFormSchema>

export const EVENT_FORM_DEFAULT_VALUES: EventFormData = {
  title: '',
  pricingMode: 'FREE',
  description: null,
  type: 'TASTING',
  status: 'DRAFT',
  startDate: '',
  endDate: '',
  locationName: null,
  locationAddress: null,
  locationCity: null,
  locationRegion: null,
  locationCountry: null,
  latitude: null,
  longitude: null,
  price: null,
  maxAttendees: null,
  currency: 'ARS',
  registrationDeadline: null,
  maxTicketsPerRegistration: 6,
  approvalMode: 'MANUAL',
  attendeeConfirmationRequired: true,
  registrationHoldMinutes: 1440,
  paymentAlias: null,
  paymentQrUrl: null,
  paymentInstructions: null,
  imageUrl: null,
  contactEmail: null,
  contactPhone: null,
  websiteUrl: null,
}

export function createEventFormDefaultValues(): EventFormData {
  const start = new Date()
  start.setSeconds(0, 0)
  start.setMinutes(0)
  start.setHours(start.getHours() + 1)

  const end = new Date(start)
  end.setHours(end.getHours() + 2)

  return {
    ...EVENT_FORM_DEFAULT_VALUES,
    startDate: toDatetimeLocal(start),
    endDate: toDatetimeLocal(end),
  }
}

/** Cancelling is not a status choice: it only happens through the cancel dialog, with a reason. */
export const STATUS_OPTIONS: { value: EventStatus; disabled?: boolean }[] = [
  { value: 'DRAFT' },
  { value: 'PUBLISHED' },
  { value: 'COMPLETED' },
]

/** Saved statuses from which an event can be marked completed: only an event that was offered. */
const COMPLETABLE_FROM: readonly EventStatus[] = ['PUBLISHED', 'SOLD_OUT', 'POSTPONED']

/**
 * Statuses the editor may offer. A new event or a draft offers draft or published; completed is offered only
 * once the event was offered (published, sold out or postponed), matching the server rule (`CANNOT_COMPLETE`).
 * Completed and cancelled are final, so such an event only shows its status, as a choice that cannot be changed;
 * a postponed event keeps its status available so the select never shows a wrong value.
 */
export function editorStatusOptions(current: EventStatus | undefined): { value: EventStatus; disabled?: boolean }[] {
  if (current === 'COMPLETED' || current === 'CANCELLED') return [{ value: current, disabled: true }]
  if (!current || !COMPLETABLE_FROM.includes(current)) return STATUS_OPTIONS.filter((option) => option.value !== 'COMPLETED')
  return current === 'POSTPONED' ? [...STATUS_OPTIONS, { value: 'POSTPONED' }] : STATUS_OPTIONS
}

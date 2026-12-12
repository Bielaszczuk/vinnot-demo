import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { queryKeys } from '@hooks/queries/queryKeys'
import { eventsService } from '@services/events.service'
import type {
  EventPaymentMethod,
  EventRegistration,
  EventRegistrationAction,
  EventRegistrationStatus,
} from '@domain/event/event.types'

interface ReviewRegistrationVariables {
  registrationId: string
  action: EventRegistrationAction
  paymentMethod?: EventPaymentMethod
  organizerNote?: string
  /** Preset reason of a rejection or waitlist; the attendee's client translates it. */
  organizerNoteCode?: string
}

export function useEventRegistrations(
  eventId: string | undefined,
  status: EventRegistrationStatus | undefined,
  page: number,
  pageSize: number,
) {
  return useQuery({
    queryKey: queryKeys.events.registrations(eventId!, {
      status,
      page,
      pageSize,
    }),
    queryFn: () =>
      eventsService.getEventRegistrations(eventId!, status, page, pageSize),
    enabled: !!eventId,
    placeholderData: keepPreviousData,
  })
}

export function useReviewEventRegistration(eventId: string) {
  const queryClient = useQueryClient()

  return useMutation<EventRegistration, Error, ReviewRegistrationVariables>({
    mutationFn: ({
      registrationId,
      action,
      paymentMethod,
      organizerNote,
      organizerNoteCode,
    }) =>
      eventsService.reviewRegistration(
        eventId,
        registrationId,
        action,
        paymentMethod,
        organizerNote,
        organizerNoteCode,
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.events.detail(eventId),
      })
      void queryClient.invalidateQueries({
        predicate: (query) =>
          query.queryKey[0] === queryKeys.events.all[0]
          && query.queryKey.includes('registrations')
          && query.queryKey.includes(eventId),
      })
      void queryClient.invalidateQueries({
        queryKey: queryKeys.partner.events.all(),
      })
    },
  })
}

import { attendanceConfirmErrorKey, eventBookingErrorKey } from "@domain/event/eventBookingError";
import { eventCapacity } from "@domain/event/eventCapacity";
import { registrationSuccessFeedback } from "@domain/event/eventRegistrationFeedback";
import { normalizeError } from "@shared/utils/apiError";
import { useRegistrationPayment } from "@/presentation/hooks/useRegistrationPayment"
import { mapsPlaceUrl } from '@domain/location/mapsLinks'
import { externalLinksService } from '@services/externalLinks.service'
import { useMemo, useCallback, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useEvent } from '@hooks/queries/event/useEvent'
import { useRegisterForEvent } from '@hooks/queries/event/useRegisterForEvent'
import {
  useConfirmEventAttendance,
  useMyEventRegistration,
} from '@hooks/queries/event/useEventRegistration'
import { useCancelRegistration } from '@hooks/queries/event/useCancelRegistration'
import { useAuth } from '@hooks/useAuth'
import { useConfirm } from '@hooks/useConfirm'
import { isPublicEvent } from '@domain/sharing/publicContent'
import { useToast } from '@hooks/useToast'
import { useBackNavigation } from '@hooks/useBackNavigation'
import { useShareLink } from '@hooks/useShareLink'
import { useCurrentTime } from '@hooks/useCurrentTime'
import { formatDate, formatTime } from '@utils/date'
import type { RegisterForEventInput } from '@domain/event/event.types'
import { calendarDaysUntil } from '@domain/event/eventCalendar'


const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export function useEventDetailsViewModel() {
  const { t, i18n } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const { isAuthenticated, user } = useAuth()
  const { addToast } = useToast()
  const { confirm } = useConfirm()

  const isValidId = !!id && UUID_RE.test(id)
  const { data: event, isLoading, isError, error, refetch } = useEvent(isValidId ? id : undefined)
  const checkout = useRegistrationPayment()
  const checkoutEnabled = checkout.enabled
  const payRegistration = async (registrationId: string) => {
    if (id) await checkout.pay(id, registrationId)
  }
  const registerMutation = useRegisterForEvent()
  // A missing event has no registration to ask for (it would only answer 404).
  const registrationQuery = useMyEventRegistration(id, isAuthenticated && isValidId && !!event)
  const confirmMutation = useConfirmEventAttendance(id ?? '')
  const cancelMutation = useCancelRegistration()

  const renderTime = useCurrentTime()
  const shareLink = useShareLink()
  const [registrationModalOpen, setRegistrationModalOpen] = useState(false)

  const isUpcoming = useMemo(() => {
    if (!event) return false
    return new Date(event.startDate) > renderTime
  }, [event, renderTime])

  const daysUntil = useMemo(() => {
    if (!event) return 0
    return calendarDaysUntil(event.startDate, renderTime)
  }, [event, renderTime])

  // Places held for pending registrations count as taken: an event full of holds is sold out.
  const capacity = useMemo(() => (event ? eventCapacity(event) : { held: 0, percent: 0, soldOut: false }), [event])
  const capacityPercent = capacity.percent
  const isSoldOut = capacity.soldOut
  const notFound = !isValidId || (isError && normalizeError(error).status === 404)

  const formattedDateRange = useMemo(() => {
    if (!event) return ''
    const start = new Date(event.startDate)
    const end = new Date(event.endDate)
    const sameDay = start.toDateString() === end.toDateString()
    if (sameDay) {
      return `${formatDate(start, undefined, i18n.language)} · ${formatTime(start, i18n.language)} - ${formatTime(end, i18n.language)}`
    }
    return `${formatDate(start, undefined, i18n.language)} ${formatTime(start, i18n.language)} — ${formatDate(end, undefined, i18n.language)} ${formatTime(end, i18n.language)}`
  }, [event, i18n.language])

  const capacityColor = useMemo(() => {
    if (capacityPercent > 85) return 'bg-danger'
    if (capacityPercent > 50) return 'bg-warning'
    return 'bg-success'
  }, [capacityPercent])


  const handleRegister = useCallback(() => {
    if (!isAuthenticated) {
      navigate(`/login?redirect=/events/${id ?? ''}`)
      return
    }
    setRegistrationModalOpen(true)
  }, [isAuthenticated, id, navigate])

  const submitRegistration = async (input: RegisterForEventInput) => {
    if (!id) return
    try {
      const registration = await registerMutation.mutateAsync({ eventId: id, input })
      setRegistrationModalOpen(false)
      const feedback = registrationSuccessFeedback(registration.status)
      if (feedback) addToast({ type: feedback.type, message: t(feedback.key) })
      // A contact link is not opened here: after the await, browsers block the new tab. The sidebar shows the
      // registration's "Contact organizer" action instead.
      if (checkoutEnabled && registration.status === "AWAITING_PAYMENT") {
        await payRegistration(registration.id)
      }
    } catch (error) {
      addToast({ type: 'error', message: t(eventBookingErrorKey(normalizeError(error).code)) })
    }
  }

  const confirmAttendance = useCallback(async () => {
    if (!registrationQuery.data) return
    try {
      await confirmMutation.mutateAsync(registrationQuery.data.id)
      addToast({ type: 'success', message: t('events.attendanceConfirmed') })
    } catch (error) {
      const outcome = attendanceConfirmErrorKey(normalizeError(error).code)
      addToast({ type: 'error', message: t(outcome.key) })
      // The hold expired or the registration changed elsewhere: show its current status and capacity.
      if (outcome.stale) void Promise.all([registrationQuery.refetch(), refetch()])
    }
  }, [registrationQuery, confirmMutation, addToast, t, refetch])

  const cancelRegistration = useCallback(async () => {
    if (!id) return
    const confirmed = await confirm({
      title: t('events.registration.cancelRegistration'),
      message: t('events.registration.cancelPrompt'),
      confirmLabel: t('events.registration.cancelRegistration'),
      cancelLabel: t('common.back'),
      variant: 'danger',
    })
    if (!confirmed) return
    try {
      await cancelMutation.mutateAsync(id)
      addToast({ type: 'success', message: t('events.registration.cancelled') })
    } catch (error) {
      addToast({ type: 'error', message: t(eventBookingErrorKey(normalizeError(error).code, 'events.registration.cancelError')) })
    }
  }, [id, confirm, t, cancelMutation, addToast])

  const shareEvent = useCallback(() => {
    if (!event) return
    return shareLink({ kind: 'events', id: event.id, title: event.title })
  }, [shareLink, event])

  const openInMaps = useCallback(() => {
    if (!event) return
    const { latitude, longitude, address, city } = event.location
    const query = [address, city].filter(Boolean).join(' ')
    externalLinksService.openInNewTab(mapsPlaceUrl({ latitude, longitude, query }))
  }, [event])

  const goBack = useBackNavigation('/events')

  const goToEvents = useCallback(() => {
    navigate('/events')
  }, [navigate])

  return {
    t,
    id,
    event,
    isLoading,
    isError: isError && !notFound,
    notFound,
    error,
    retry: refetch,
    isUpcoming,
    daysUntil,
    capacityPercent,
    heldSpots: capacity.held,
    isSoldOut,
    formattedDateRange,
    capacityColor,
    registerPending: registerMutation.isPending || checkout.pending,
    registration: registrationQuery.data ?? null,
    registrationModalOpen,
    setRegistrationModalOpen,
    registrationDefaultName: user?.name ?? '',
    registrationDefaultEmail: user?.email ?? '',
    registrationDefaultPhone: user?.phoneNumber ?? '',
    handleRegister,
    submitRegistration,
    confirmAttendance,
    cancelRegistration,
    payNow: checkoutEnabled ? () => registrationQuery.data && void payRegistration(registrationQuery.data.id) : undefined,
    registrationActionPending:
      confirmMutation.isPending || cancelMutation.isPending || checkout.pending,
    canShare: !!event && isPublicEvent(event),
    shareEvent,
    openInMaps,
    goBack,
    goToEvents,
  }
}

import { act, renderHook } from '@testing-library/react-native';
import { useRegistrationPayment } from './useRegistrationPayment';

const mockStart = jest.fn();
const mockShowError = jest.fn();
const mockEnv = { eventPaymentsEnabled: true };
jest.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }));
jest.mock('@/presentation/hooks/useEventCheckout', () => ({ useEventCheckout: () => ({ start: mockStart, pending: true }) }));
jest.mock('@/presentation/providers/ToastProvider', () => ({ useToast: () => ({ showError: mockShowError }) }));
jest.mock('@/presentation/store/mutationAdapter', () => ({ getMutationErrorCode: (error: { code?: string }) => error?.code }));
jest.mock('@/shared/config/env', () => ({ env: { get eventPaymentsEnabled() { return mockEnv.eventPaymentsEnabled; } } }));

beforeEach(() => {
  jest.clearAllMocks();
  mockEnv.eventPaymentsEnabled = true;
});

it('starts the checkout of the registration and reports the payment switch and pending state', async () => {
  mockStart.mockResolvedValueOnce(true);
  const { result } = renderHook(() => useRegistrationPayment());
  expect(result.current.enabled).toBe(true);
  expect(result.current.pending).toBe(true);
  await act(async () => { await result.current.pay('event', 'registration'); });
  expect(mockStart).toHaveBeenCalledWith('event', 'registration');
  expect(mockShowError).not.toHaveBeenCalled();
});

it('says a checkout is already being prepared, and explains a refused one', async () => {
  mockStart.mockResolvedValueOnce(false).mockRejectedValueOnce({ code: 'EVENT_PAYMENTS_UNAVAILABLE' }).mockRejectedValueOnce({});
  const { result } = renderHook(() => useRegistrationPayment());
  await act(async () => { await result.current.pay('event', 'registration'); });
  expect(mockShowError).toHaveBeenLastCalledWith('eventBooking.checkoutPending');
  await act(async () => { await result.current.pay('event', 'registration'); });
  expect(mockShowError).toHaveBeenLastCalledWith('eventBooking.paymentsUnavailable');
  await act(async () => { await result.current.pay('event', 'registration'); });
  expect(mockShowError).toHaveBeenLastCalledWith('eventBooking.checkoutError');
});

it('is disabled while event payments are switched off', () => {
  mockEnv.eventPaymentsEnabled = false;
  const { result } = renderHook(() => useRegistrationPayment());
  expect(result.current.enabled).toBe(false);
});

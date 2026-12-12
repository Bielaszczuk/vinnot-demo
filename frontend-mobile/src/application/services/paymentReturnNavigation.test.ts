import { paymentReturnNavigation } from './paymentReturnNavigation';
it('only restores event-management destinations', () => {
  expect(paymentReturnNavigation.destination()).toBe('/partner/events');
  paymentReturnNavigation.remember('/admin/events');
  expect(paymentReturnNavigation.destination()).toBe('/admin/events');
  paymentReturnNavigation.remember('https://evil.test');
  expect(paymentReturnNavigation.destination()).toBe('/partner/events');
});

it('hands a failed account link to one listener, now or once it subscribes, and forgets it on a new attempt', () => {
  const early = jest.fn();
  paymentReturnNavigation.linkFailed();
  const unsubscribe = paymentReturnNavigation.onLinkFailure(early);
  expect(early).toHaveBeenCalledTimes(1);
  paymentReturnNavigation.linkFailed();
  expect(early).toHaveBeenCalledTimes(2);
  unsubscribe();

  paymentReturnNavigation.linkFailed();
  paymentReturnNavigation.remember('/partner/events');
  const late = jest.fn();
  paymentReturnNavigation.onLinkFailure(late)();
  expect(late).not.toHaveBeenCalled();
});

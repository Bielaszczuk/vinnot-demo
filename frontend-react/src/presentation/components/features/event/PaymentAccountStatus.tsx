import { useTranslation } from 'react-i18next'
import { illustrations } from '@shared/illustrations'
import { LinkButton } from '@components/ui/LinkButton'
import { usePaymentAccountStatus } from '@/presentation/hooks/usePaymentAccountStatus'
import { formatNumber } from '@/shared/utils/format'

export function PaymentAccountStatus() {
  const { t } = useTranslation()
  const account = usePaymentAccountStatus()
  const connected = account.data?.connected === true
  const percent = account.data?.commissionPercent
  return (
    <div className="space-y-3">
      {typeof percent === 'number' && (
        <p className="text-sm text-gray-600">
          {t('eventEditor.commissionRate', {
            rate: formatNumber(percent, { maximumFractionDigits: 2 }),
          })}
        </p>
      )}
      {connected ? (
        <div
          role="status"
          className="flex items-start gap-3 rounded-xl border border-success/20 bg-success-soft p-4"
        >
          <img src={illustrations.paymentConfirmed} alt="" width={48} height={48} className="h-12 w-12 shrink-0 object-contain" />
          <div>
            <p className="text-sm font-semibold text-success">
              {t('eventEditor.paymentsConnected')}
            </p>
            <p className="mt-1 text-sm text-gray-700">
              {t('eventEditor.paymentsConnectedDetail')}
            </p>
          </div>
        </div>
      ) : account.isError && !account.isLoading ? (
        <p role="status" className="flex items-center gap-3 text-sm text-gray-600">
          <img src={illustrations.server} alt="" width={48} height={48} className="h-12 w-12 shrink-0 object-contain" />
          <span>{t('eventEditor.paymentsStatusError')}</span>
        </p>
      ) : (
        <p role="status" className="text-sm text-gray-600">
          {t(account.isLoading ? 'eventEditor.checkingPayments' : 'eventEditor.connectPaymentsWeb')}
        </p>
      )}
      {!account.isLoading && (
        <LinkButton href="/partner/payments" external variant="link">
          {t(
            connected
              ? 'eventEditor.reconnectPayments'
              : 'eventEditor.connectPayments',
          )}
        </LinkButton>
      )}
    </div>
  )
}

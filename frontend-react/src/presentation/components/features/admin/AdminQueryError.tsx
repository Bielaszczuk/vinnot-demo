import { useTranslation } from 'react-i18next'
import { EmptyState } from '@components/ui/EmptyState'

/** A failed admin read: the 500 watercolor, kept compact so the table keeps its place, and an explicit retry. */
export function AdminQueryError({ retry }: { retry: () => unknown }) {
  const { t } = useTranslation()
  return <div role="alert">
    <EmptyState
      compact
      illustration="server"
      title={t('admin.feedback.loadError')}
      action={<button type="button" className="rounded-lg border px-4 py-2" onClick={() => void retry()}>{t('common.retry')}</button>}
    />
  </div>
}

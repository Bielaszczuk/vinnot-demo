import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { AnnouncementRecord } from '@domain/admin/announcement'
import { PUSH_OUTCOMES, type PushEngagement, type PushMetrics } from '@domain/admin/pushAdministration'
import { AnnouncementHistory } from './AnnouncementHistory'
import { PushEngagementTable } from './PushEngagementTable'
import { PushMetricsTable } from './PushMetricsTable'

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (key: string) => key, i18n: { language: 'en-US', resolvedLanguage: 'en-US' } }),
}))
afterEach(cleanup)

/** First cell text of every body row, in display order. */
function firstColumn() {
  return screen.getAllByRole('row').slice(1).map((row) => row.querySelector('td, th')?.textContent ?? '')
}

function clickHeader(name: string) {
  fireEvent.click(screen.getByRole('button', { name }))
}

const stats = { emailsSent: 0, emailsFailed: 0, pushesSent: 0, pushesFailed: 0, pushesOpened: 0 }
function record(id: string, title: string, recipients: number, completed: boolean): AnnouncementRecord {
  return {
    id, title, recipients, kind: 'NEWS', test: false, destination: 'HOME', sentBy: 'admin', createdAt: '2026-11-01T10:00:00Z',
    completedAt: completed ? '2026-11-01T10:05:00Z' : null, stats,
    audience: { email: false, push: false, language: null, countryId: null, regionId: null, role: null },
  }
}

describe('client-side order of the notification tables', () => {
  it('orders the announcement history by recipients and title over the loaded rows', () => {
    const records = [record('1', 'Beta', 50, true), record('2', 'alpha', 900, false), record('3', 'Gamma', 5, true)]
    render(<AnnouncementHistory records={records} loading={false} failed={false} retry={vi.fn()} onOpen={vi.fn()} />)
    expect(firstColumn().map((text) => text.split('Nov')[0])).toEqual(['Beta', 'alpha', 'Gamma'])

    clickHeader('admin.notifications.history.recipients')
    expect(screen.getByRole('columnheader', { name: 'admin.notifications.history.recipients' })).toHaveAttribute('aria-sort', 'ascending')
    expect(firstColumn().map((text) => text.split('Nov')[0])).toEqual(['Gamma', 'Beta', 'alpha'])
    clickHeader('admin.notifications.history.recipients')
    expect(firstColumn().map((text) => text.split('Nov')[0])).toEqual(['alpha', 'Beta', 'Gamma'])

    clickHeader('admin.notifications.history.title')
    expect(firstColumn().map((text) => text.split('Nov')[0])).toEqual(['alpha', 'Beta', 'Gamma'])
    clickHeader('admin.notifications.history.status')
    expect(firstColumn().map((text) => text.split('Nov')[0])).toEqual(['Beta', 'Gamma', 'alpha'])
    clickHeader('admin.notifications.history.kind')
    expect(screen.getByRole('columnheader', { name: 'admin.notifications.history.kind' })).toHaveAttribute('aria-sort', 'ascending')
    expect(screen.getByRole('columnheader', { name: 'admin.notifications.history.results' })).not.toHaveAttribute('aria-sort')
  })

  it('orders push outcomes per type by a chosen outcome', () => {
    const counts = (sent: number) => ({ ...Object.fromEntries(PUSH_OUTCOMES.map((outcome) => [outcome, 0])), SENT: sent }) as PushMetrics['types'][number]['counts']
    const metrics: PushMetrics = { days: 7, from: '2026-11-01', types: [{ type: 'B', counts: counts(3) }, { type: 'A', counts: counts(10) }] }
    render(<PushMetricsTable metrics={metrics} days={7} loading={false} typeLabel={(type) => `label:${type}`} onDaysChange={vi.fn()} />)
    expect(firstColumn()).toEqual(['label:B', 'label:A'])
    clickHeader('admin.notifications.metrics.outcomes.SENT')
    clickHeader('admin.notifications.metrics.outcomes.SENT')
    expect(firstColumn()).toEqual(['label:A', 'label:B'])
    clickHeader('admin.notifications.metrics.type')
    expect(firstColumn()).toEqual(['label:A', 'label:B'])
  })

  it('orders engagement by open rate with empty rates last, and by state', () => {
    const engagement: PushEngagement = {
      days: 7, since: '2026-11-01',
      types: [
        { type: 'X', category: 'C', sent: 10, opened: 1, openRate: 0.1, optedOut: 2, heldOut: 0, paused: false },
        { type: 'Y', category: 'C', sent: 0, opened: 0, openRate: null, optedOut: 0, heldOut: 0, paused: true },
        { type: 'Z', category: 'C', sent: 20, opened: 10, openRate: 0.5, optedOut: 1, heldOut: 0, paused: false },
      ],
    }
    render(<PushEngagementTable engagement={engagement} days={7} loading={false} typeLabel={(type) => `label:${type}`} onDaysChange={vi.fn()} />)
    clickHeader('admin.notifications.engagement.openRate')
    clickHeader('admin.notifications.engagement.openRate')
    expect(firstColumn()).toEqual(['label:Z', 'label:X', 'label:Y'])
    clickHeader('admin.notifications.engagement.state')
    expect(firstColumn()).toEqual(['label:X', 'label:Z', 'label:Y'])
    for (const column of ['sent', 'opened', 'optedOut']) clickHeader(`admin.notifications.engagement.${column}`)
    expect(firstColumn()).toEqual(['label:Y', 'label:Z', 'label:X'])
    clickHeader('admin.notifications.metrics.type')
    expect(firstColumn()).toEqual(['label:X', 'label:Y', 'label:Z'])
  })
})

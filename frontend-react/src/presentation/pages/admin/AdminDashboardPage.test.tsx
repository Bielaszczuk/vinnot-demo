import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, expect, it, vi } from 'vitest'
import { AdminDashboardPage } from './AdminDashboardPage'

const auth = vi.hoisted(() => ({ admin: true, stats: undefined as Record<string, number | null> | undefined }))
vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key, i18n: { language: 'es-AR', resolvedLanguage: 'es-AR' } }) }))
vi.mock('@hooks/useAuth', () => ({ useAuth: () => ({ user: { name: 'QA' }, hasRole: (role: string) => role !== 'ROLE_ADMIN' || auth.admin }) }))
vi.mock('@hooks/queries/admin', () => ({ useAdminStats: () => ({ data: auth.stats, isLoading: false, isError: false, refetch: vi.fn() }) }))
vi.mock('@components/features/community/CommunityOverview', () => ({ ModerationShortcuts: () => <p>moderation-workload-panel</p> }))

beforeEach(() => { auth.admin = true; auth.stats = undefined })

it.each([true, false])('opens the moderation workload from a quick action, not at the top (admin: %s)', (admin) => {
  auth.admin = admin
  render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>)
  expect(screen.queryByText('moderation-workload-panel')).toBeNull()
  const link = screen.getByRole('link', { name: /admin\.dashboard\.quickActions\.moderation\.title/ })
  expect(link).toHaveAttribute('href', '/admin/community')
  expect(link).toHaveTextContent('admin.dashboard.quickActions.moderation.desc')
})

it.each([true, false])('links the wine submissions queue from a quick action (admin: %s)', (admin) => {
  auth.admin = admin
  render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>)
  const link = screen.getByRole('link', { name: /admin\.dashboard\.quickActions\.wineSubmissions\.title/ })
  expect(link).toHaveAttribute('href', '/admin/wine-submissions')
  expect(link).toHaveTextContent('admin.dashboard.quickActions.wineSubmissions.desc')
})

it.each([true, false])('links the catalog suggestions queue next to the wine submissions (admin: %s)', (admin) => {
  auth.admin = admin
  render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>)
  const link = screen.getByRole('link', { name: /admin\.dashboard\.quickActions\.catalogSuggestions\.title/ })
  expect(link).toHaveAttribute('href', '/admin/catalog-suggestions')
  expect(link).toHaveTextContent('admin.dashboard.quickActions.catalogSuggestions.desc')
  const links = screen.getAllByRole('link').map((item) => item.getAttribute('href'))
  expect(links.indexOf('/admin/catalog-suggestions')).toBe(links.indexOf('/admin/wine-submissions') + 1)
})

it('never renders the user totals a moderator does not receive', () => {
  auth.admin = false
  auth.stats = { users: null, wines: 4, wineries: 2, events: 1, routes: 1, reviews: 9, activeUsers: null, publishedEvents: 1, publishedRoutes: 0 }
  render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>)
  expect(screen.queryByText('admin.dashboard.cards.users')).toBeNull()
  expect(screen.queryByText('admin.dashboard.stats.activeUsers')).toBeNull()
  expect(screen.getByText('admin.dashboard.stats.publishedEvents')).toBeInTheDocument()
  expect(screen.getByText('admin.dashboard.cards.wines')).toBeInTheDocument()
})

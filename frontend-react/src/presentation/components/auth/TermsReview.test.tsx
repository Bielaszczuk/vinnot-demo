import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import type { useLegalAgreement } from '@/presentation/hooks/useLegalAgreement'
import { TermsReview } from './TermsReview'
import { illustrations } from '@shared/illustrations'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))

const agreement = (checked: boolean) => ({
  document: { title: 'Terms', version: 'v1', summary: 'Summary', sections: [], contentHash: 'h' },
  error: false, loading: false, checked, setChecked: vi.fn(), retry: vi.fn(), sending: false,
}) as unknown as ReturnType<typeof useLegalAgreement>

const mount = (checked: boolean, consentReminder: number) =>
  <MemoryRouter><TermsReview agreement={agreement(checked)} consentReminder={consentReminder} /></MemoryRouter>

it('says the terms are required and focuses the checkbox on each submit without them', () => {
  const view = render(mount(false, 0))
  expect(screen.queryByText('legalAgreement.acceptRequired')).toBeNull()
  view.rerender(mount(false, 1))
  const checkbox = screen.getByRole('checkbox', { name: 'legalAgreement.accept' })
  expect(checkbox).toHaveAttribute('aria-labelledby')
  expect(screen.getByRole('alert')).toHaveTextContent('legalAgreement.acceptRequired')
  expect(checkbox).toHaveFocus()
  expect(checkbox).toHaveAttribute('aria-invalid', 'true')
  expect(checkbox).toHaveAttribute('aria-describedby', screen.getByRole('alert').id)
})

it('drops the reminder once the terms are accepted', () => {
  render(mount(true, 2))
  expect(screen.queryByText('legalAgreement.acceptRequired')).toBeNull()
  expect(screen.getByRole('checkbox')).not.toHaveAttribute('aria-invalid')
})

it('shows the connection illustration and a reload when the terms fail to load', () => {
  const retry = vi.fn()
  const failed = { ...agreement(false), document: null, error: true, retry } as unknown as ReturnType<typeof useLegalAgreement>
  render(<MemoryRouter><TermsReview agreement={failed} /></MemoryRouter>)
  const alert = screen.getByRole('alert')
  expect(alert.querySelector('img')).toHaveAttribute('src', illustrations.offline)
  expect(alert.querySelector('img')).toHaveAttribute('alt', '')
  expect(screen.getByRole('heading', { name: 'legalAgreement.loadError' })).toBeInTheDocument()
  screen.getByRole('button', { name: 'legalAgreement.reload' }).click()
  expect(retry).toHaveBeenCalledTimes(1)
})

import { fireEvent, render, screen } from '@testing-library/react'
import { expect, it, vi } from 'vitest'
import { illustrations } from '@shared/illustrations'
import { AdminQueryError } from './AdminQueryError'

vi.mock('react-i18next', () => ({ useTranslation: () => ({ t: (key: string) => key }) }))

it('shows the server illustration, the load error and an explicit retry', () => {
  const retry = vi.fn()
  render(<AdminQueryError retry={retry} />)
  const alert = screen.getByRole('alert')
  expect(alert.querySelector('img')).toHaveAttribute('src', illustrations.server)
  expect(alert.querySelector('img')).toHaveAttribute('alt', '')
  expect(screen.getByRole('heading', { name: 'admin.feedback.loadError' })).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'common.retry' }))
  expect(retry).toHaveBeenCalledTimes(1)
})

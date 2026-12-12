import { describe, expect, it } from 'vitest'
import { navigationItems } from './navigation'
import { ROLES } from './roles'

describe('administrative navigation', () => {
  it('opens the administration entry to admins and moderators only', () => {
    const admin = navigationItems.find(item => item.path === '/admin')
    expect(admin?.roles).toEqual(expect.arrayContaining([ROLES.ADMIN, ROLES.MODERATOR]))
    expect(admin?.roles).not.toContain(ROLES.USER)
    expect(admin?.roles).not.toContain(ROLES.PARTNER)
  })
})

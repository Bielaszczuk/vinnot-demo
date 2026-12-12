import { ROLES } from '@config/roles'

/**
 * Icon of a navigation item. The presentation layer maps each key to a
 * Lucide icon (`components/layout/navIcons.ts`), so this config stays free of
 * UI code.
 */
export type NavigationIcon =
  | 'wines'
  | 'events'
  | 'routes'
  | 'scan'
  | 'cellar'
  | 'admin'

/**
 * Navigation item interface with RBAC support
 */
export interface NavigationItem {
  path: string
  labelKey: string
  icon: NavigationIcon
  exact?: boolean
  requiresAuth?: boolean
  guestOnly?: boolean
  roles?: string[]
}

/**
 * Main navigation items for the application
 * Items are filtered based on authentication and user roles
 */
export const navigationItems: NavigationItem[] = [
  {
    path: '/wines',
    labelKey: 'nav.wines',
    icon: 'wines',
  },
  {
    path: '/events',
    labelKey: 'nav.events',
    icon: 'events',
  },
  {
    path: '/wine-routes',
    labelKey: 'nav.routes',
    icon: 'routes',
  },
  {
    path: '/wines/scan',
    labelKey: 'nav.scan',
    icon: 'scan',
    requiresAuth: true,
    roles: [ROLES.USER, ROLES.PARTNER, ROLES.MODERATOR, ROLES.ADMIN],
  },
  {
    path: '/cellar',
    labelKey: 'nav.cellar',
    icon: 'cellar',
    requiresAuth: true,
    roles: [ROLES.USER, ROLES.PARTNER, ROLES.MODERATOR, ROLES.ADMIN],
  },
  {
    path: '/admin',
    labelKey: 'nav.admin',
    icon: 'admin',
    requiresAuth: true,
    roles: [ROLES.ADMIN, ROLES.MODERATOR],
  },
]

export default navigationItems

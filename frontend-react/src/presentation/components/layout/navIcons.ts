import {
  CalendarDays,
  Route,
  ScanLine,
  ShieldCheck,
  Warehouse,
  Wine,
  type LucideIcon,
} from 'lucide-react'
import type { NavigationIcon } from '@config/navigation'

/** The Lucide icon drawn for each navigation entry. */
export const navIcons: Record<NavigationIcon, LucideIcon> = {
  wines: Wine,
  events: CalendarDays,
  routes: Route,
  scan: ScanLine,
  cellar: Warehouse,
  admin: ShieldCheck,
}

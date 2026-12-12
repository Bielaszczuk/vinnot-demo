/**
 * Art for the slide spot illustrations (#556), by spot code: the watercolor spot library (S59f), byte-identical copies
 * of the backend renderer's `marketing/render/spots` files (a test pins the parity). Only this admin module imports it,
 * so the URLs live in the admin social posts chunk and each image is fetched only when a slide shows its spot.
 */
import { isSpotCode, type SpotCode } from '@domain/admin/socialSlide'

const files = import.meta.glob<string>('@assets/spots/*.webp', { eager: true, query: '?url', import: 'default' })

export const SPOT_ART: Partial<Record<SpotCode, string>> = Object.fromEntries(
  Object.entries(files)
    .map(([path, url]) => [path.slice(path.lastIndexOf('/') + 1, -'.webp'.length), url] as const)
    .filter(([code]) => isSpotCode(code)),
)

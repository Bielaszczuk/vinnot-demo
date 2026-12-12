/**
 * One slide spot illustration (#556), named by its localized spot name. A neutral placeholder showing that name stays
 * while the art loads, when it fails, and for a spot without art; the art itself is decorative and lazy loaded.
 */
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { SpotCode } from '@domain/admin/socialSlide'
import { SPOT_ART } from './spotArt'

export function SlideSpot({ code, art = SPOT_ART }: { code: SpotCode; art?: Partial<Record<SpotCode, string>> }) {
  const { t } = useTranslation()
  const [loadedSrc, setLoadedSrc] = useState<string | null>(null)
  const name = t(`admin.socialPosts.design.spots.${code}`)
  const src = art[code]
  const shown = src !== undefined && loadedSrc === src
  return (
    <span
      role="img"
      aria-label={name}
      data-spot={code}
      className={`relative flex h-16 w-16 shrink-0 items-center justify-center rounded-xl text-center text-2xs leading-tight text-wine-700 ${shown ? '' : 'border border-dashed border-wine-300 bg-white/70 p-1'}`}
    >
      {!shown && name}
      {src && (
        <img
          src={src}
          alt=""
          loading="lazy"
          decoding="async"
          onLoad={() => setLoadedSrc(src)}
          className={`absolute inset-0 h-full w-full object-contain ${shown ? 'opacity-100' : 'opacity-0'}`}
        />
      )}
    </span>
  )
}

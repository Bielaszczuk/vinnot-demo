/**
 * ImageWithFallback — base UI component
 *
 * Displays an image with a fallback when loading fails.
 */

import { useState, type ImgHTMLAttributes } from 'react'

interface ImageWithFallbackProps extends ImgHTMLAttributes<HTMLImageElement> {
  fallbackSrc?: string
  fallbackElement?: React.ReactNode
}

/** Neutral picture placeholder without words, so it reads the same in every interface language. */
const defaultFallback =
  'data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIyMDAiIGhlaWdodD0iMjAwIiB2aWV3Qm94PSIwIDAgMjAwIDIwMCI+PHJlY3Qgd2lkdGg9IjIwMCIgaGVpZ2h0PSIyMDAiIGZpbGw9IiNlNWU3ZWIiLz48ZyBmaWxsPSJub25lIiBzdHJva2U9IiM5Y2EzYWYiIHN0cm9rZS13aWR0aD0iNiIgc3Ryb2tlLWxpbmVqb2luPSJyb3VuZCI+PHJlY3QgeD0iNjIiIHk9IjcwIiB3aWR0aD0iNzYiIGhlaWdodD0iNjAiIHJ4PSI2Ii8+PHBhdGggZD0iTTYyIDExOGwyMi0yMCAxOCAxNiAxNC0xMiAyMiAxOCIvPjwvZz48Y2lyY2xlIGN4PSIxMTgiIGN5PSI5MCIgcj0iNyIgZmlsbD0iIzljYTNhZiIvPjwvc3ZnPg=='

export function ImageWithFallback({
  src,
  alt = '',
  fallbackSrc = defaultFallback,
  fallbackElement,
  className = '',
  onError,
  ...props
}: ImageWithFallbackProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null)
  const source = src?.trim()
  const hasError = !source || failedSrc === source
  const [failedFallback, setFailedFallback] = useState<string | null>(null)

  if (hasError && fallbackElement) {
    return <>{fallbackElement}</>
  }

  if (hasError && failedFallback === fallbackSrc) {
    return <span role={alt ? 'img' : undefined} aria-label={alt || undefined} className={`inline-block bg-wine-50 ${className}`} />
  }

  return (
    <img
      src={hasError ? fallbackSrc : source}
      alt={alt}
      className={className}
      onError={(event) => {
        if (hasError) setFailedFallback(fallbackSrc)
        else setFailedSrc(source ?? null)
        onError?.(event)
      }}
      {...props}
    />
  )
}

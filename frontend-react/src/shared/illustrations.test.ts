/// <reference types="node" />
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { illustrationAspectRatio, illustrations, type IllustrationKey } from './illustrations'

/** Canvas size from the extended WebP (VP8X) header. */
function webpSize(resource: Buffer) {
  return { width: 1 + resource.readUIntLE(24, 3), height: 1 + resource.readUIntLE(27, 3) }
}

/** `key -> file name` pairs declared by a registry source file. */
function registryFiles(source: string) {
  return Object.fromEntries(
    [...source.matchAll(/^import (\w+) from "[^"]*\/illustrations\/([\w-]+\.webp)";$/gm)].map(
      ([, key, file]) => [key, file],
    ),
  )
}

describe('bundled illustration contract', () => {
  it('ships transparent, bounded WebP resources identical to the mobile assets', () => {
    for (const url of Object.values(illustrations)) {
      const resource = readFileSync(resolve(url.replace(/^\//, '')))
      const name = url.split('/').at(-1)!
      expect(resource.equals(readFileSync(resolve('../frontend-mobile/assets/images/illustrations', name)))).toBe(true)
      expect(resource.length).toBeLessThan(260_000)
      expect(resource.subarray(0, 4).toString()).toBe('RIFF')
      expect(resource.subarray(8, 12).toString()).toBe('WEBP')
      // Extended WebP's alpha feature bit must survive conversion.
      expect(resource.subarray(12, 16).toString()).toBe('VP8X')
      expect(resource[20]! & 0x10).toBe(0x10)
    }
  })

  it('declares the same keys for the same files on web and mobile', () => {
    const web = registryFiles(readFileSync(resolve('src/shared/illustrations.ts'), 'utf8'))
    const mobile = registryFiles(readFileSync(resolve('../frontend-mobile/src/shared/illustrations.ts'), 'utf8'))
    expect(Object.keys(web).sort()).toEqual(Object.keys(illustrations).sort())
    expect(mobile).toEqual(web)
  })

  it('registers the state art of the 2026-11 audit', () => {
    expect(Object.keys(illustrations)).toEqual(
      expect.arrayContaining([
        'updateRequired',
        'paymentNotCompleted',
        'cameraPermission',
        'sessionExpired',
        'paymentConfirmed',
        'refund',
        'emailLetter',
        'privateCellar',
        'aiProfileEmpty',
        'mapUnavailable',
        'eventCancelled',
      ]),
    )
  })

  it('declares the real aspect ratio of every illustration (4:3 scenes, 1:1 still lifes)', () => {
    for (const [key, url] of Object.entries(illustrations)) {
      const { width, height } = webpSize(readFileSync(resolve(url.replace(/^\//, ''))))
      expect(width, key).toBeLessThanOrEqual(960)
      expect(illustrationAspectRatio(key as IllustrationKey), key).toBeCloseTo(width / height, 2)
    }
  })
})

describe('share landing assets', () => {
  it('serves the shared link not-found page the same 404 illustration the app bundles', () => {
    const shareCopy = readFileSync(resolve('public/share-assets/404.webp'))
    expect(shareCopy.equals(readFileSync(resolve('src/shared/assets/illustrations/404.webp')))).toBe(true)
  })
})

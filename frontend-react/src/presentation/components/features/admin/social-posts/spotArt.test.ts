/// <reference types="node" />
import { readdirSync, readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { SPOT_CODES } from '@domain/admin/socialSlide'
import { SPOT_ART } from './spotArt'

const WEB_SPOTS = 'src/shared/assets/spots'
const BACKEND_SPOTS = '../backend/src/main/resources/marketing/render/spots'

describe('slide spot art', () => {
  it('registers one web asset for every spot code of the catalog', () => {
    expect(Object.keys(SPOT_ART).sort()).toEqual([...SPOT_CODES].sort())
    for (const code of SPOT_CODES) expect(SPOT_ART[code], code).toMatch(new RegExp(`/${code}\\.webp$`))
  })

  it('ships exactly the catalog, with no extra files', () => {
    expect(readdirSync(resolve(WEB_SPOTS)).sort()).toEqual(SPOT_CODES.map((code) => `${code}.webp`).sort())
  })

  it('keeps every spot byte-identical to the backend renderer art', () => {
    for (const code of SPOT_CODES) {
      const web = readFileSync(resolve(SPOT_ART[code]!.replace(/^\//, '')))
      expect(web.equals(readFileSync(resolve(BACKEND_SPOTS, `${code}.webp`))), code).toBe(true)
    }
  })
})

import { describe, expect, it } from 'vitest'
import {
  COVER_MAX_BYTES,
  validateCoverDimensions,
  validateCoverFile,
  validateCoverSize,
  validateCoverType,
} from './cover-upload'

describe('cover-upload validation', () => {
  it('accepts supported image types', () => {
    expect(validateCoverType('image/jpeg')).toBeNull()
    expect(validateCoverType('image/png')).toBeNull()
    expect(validateCoverType('image/webp')).toBeNull()
  })

  it('rejects unsupported image types', () => {
    expect(validateCoverType('image/gif')).toContain('JPG')
    expect(validateCoverType('video/mp4')).toContain('JPG')
  })

  it('validates size boundaries', () => {
    expect(validateCoverSize(1)).toBeNull()
    expect(validateCoverSize(COVER_MAX_BYTES)).toBeNull()
    expect(validateCoverSize(COVER_MAX_BYTES + 1)).toContain('5 MB')
    expect(validateCoverSize(0)).toContain('无效')
  })

  it('validates dimensions', () => {
    expect(validateCoverDimensions(640, 360)).toBeNull()
    expect(validateCoverDimensions(159, 360)).toContain('尺寸')
    expect(validateCoverDimensions(640, 89)).toContain('尺寸')
    expect(validateCoverDimensions(8001, 360)).toContain('尺寸')
  })

  it('combines type and size checks', () => {
    expect(validateCoverFile({ type: 'image/png', size: 1024 })).toBeNull()
    expect(validateCoverFile({ type: 'image/gif', size: 1024 })).toContain('JPG')
    expect(validateCoverFile({ type: 'image/png', size: COVER_MAX_BYTES + 1 })).toContain('5 MB')
  })
})

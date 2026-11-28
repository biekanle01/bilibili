import { describe, expect, it, vi } from 'vitest'
import {
  SEEK_STEP_SECONDS,
  VOLUME_STEP,
  handlePlayerShortcut,
  isEditableTarget,
  resolvePlayerShortcut,
} from './player-shortcuts'

function createActions() {
  return {
    togglePlay: vi.fn(),
    seekBy: vi.fn(),
    changeVolume: vi.fn(),
    toggleMute: vi.fn(),
    toggleFullscreen: vi.fn(),
  }
}

describe('resolvePlayerShortcut', () => {
  it('maps space to play/pause toggle', () => {
    expect(resolvePlayerShortcut({ key: ' ' })).toEqual({ type: 'toggle-play' })
  })

  it('maps arrow keys to seek and volume commands', () => {
    expect(resolvePlayerShortcut({ key: 'ArrowLeft' })).toEqual({
      type: 'seek',
      delta: -SEEK_STEP_SECONDS,
    })
    expect(resolvePlayerShortcut({ key: 'ArrowRight' })).toEqual({
      type: 'seek',
      delta: SEEK_STEP_SECONDS,
    })
    expect(resolvePlayerShortcut({ key: 'ArrowUp' })).toEqual({
      type: 'volume',
      delta: VOLUME_STEP,
    })
    expect(resolvePlayerShortcut({ key: 'ArrowDown' })).toEqual({
      type: 'volume',
      delta: -VOLUME_STEP,
    })
  })

  it('maps M and F case-insensitively', () => {
    expect(resolvePlayerShortcut({ key: 'm' })).toEqual({ type: 'toggle-mute' })
    expect(resolvePlayerShortcut({ key: 'M' })).toEqual({ type: 'toggle-mute' })
    expect(resolvePlayerShortcut({ key: 'f' })).toEqual({ type: 'toggle-fullscreen' })
    expect(resolvePlayerShortcut({ key: 'F' })).toEqual({ type: 'toggle-fullscreen' })
  })

  it('ignores unrelated keys', () => {
    expect(resolvePlayerShortcut({ key: 'a' })).toBeNull()
    expect(resolvePlayerShortcut({ key: 'Enter' })).toBeNull()
  })

  it('ignores shortcuts with modifier keys', () => {
    expect(resolvePlayerShortcut({ key: ' ', ctrlKey: true })).toBeNull()
    expect(resolvePlayerShortcut({ key: 'f', metaKey: true })).toBeNull()
    expect(resolvePlayerShortcut({ key: 'm', altKey: true })).toBeNull()
  })

  it('ignores shortcuts when an editable element is focused', () => {
    expect(resolvePlayerShortcut({ key: ' ', target: { tagName: 'INPUT' } as unknown as EventTarget })).toBeNull()
    expect(resolvePlayerShortcut({ key: 'ArrowUp', target: { tagName: 'textarea' } as unknown as EventTarget })).toBeNull()
    expect(resolvePlayerShortcut({ key: 'm', target: { tagName: 'SELECT' } as unknown as EventTarget })).toBeNull()
    expect(
      resolvePlayerShortcut({
        key: 'f',
        target: { tagName: 'DIV', isContentEditable: true } as unknown as EventTarget,
      }),
    ).toBeNull()
  })

  it('detects editable and interactive targets', () => {
    expect(isEditableTarget({ tagName: 'INPUT' } as unknown as EventTarget)).toBe(true)
    expect(isEditableTarget({ tagName: 'BUTTON' } as unknown as EventTarget)).toBe(true)
    expect(isEditableTarget({ tagName: 'DIV' } as unknown as EventTarget)).toBe(false)
    expect(isEditableTarget(null)).toBe(false)
    expect(
      isEditableTarget({
        tagName: 'BUTTON',
        closest: (selector: string) => (selector.includes('data-video-player') ? {} : null),
      } as unknown as EventTarget),
    ).toBe(false)
    expect(
      isEditableTarget({
        tagName: 'SPAN',
        closest: (selector: string) => (selector.includes('listbox') ? {} : null),
      } as unknown as EventTarget),
    ).toBe(true)
  })
})

describe('handlePlayerShortcut', () => {
  it('dispatches toggle play and prevents default scroll', () => {
    const actions = createActions()
    const preventDefault = vi.fn()

    const handled = handlePlayerShortcut({ key: ' ', preventDefault }, actions)

    expect(handled).toBe(true)
    expect(preventDefault).toHaveBeenCalledTimes(1)
    expect(actions.togglePlay).toHaveBeenCalledTimes(1)
  })

  it('dispatches seek and volume commands with correct deltas', () => {
    const actions = createActions()

    handlePlayerShortcut({ key: 'ArrowRight' }, actions)
    handlePlayerShortcut({ key: 'ArrowDown' }, actions)

    expect(actions.seekBy).toHaveBeenCalledWith(SEEK_STEP_SECONDS)
    expect(actions.changeVolume).toHaveBeenCalledWith(-VOLUME_STEP)
  })

  it('does not dispatch for editable focus and does not prevent default', () => {
    const actions = createActions()
    const preventDefault = vi.fn()

    const handled = handlePlayerShortcut(
      { key: ' ', target: { tagName: 'INPUT' } as unknown as EventTarget, preventDefault },
      actions,
    )

    expect(handled).toBe(false)
    expect(preventDefault).not.toHaveBeenCalled()
    expect(actions.togglePlay).not.toHaveBeenCalled()
  })
})

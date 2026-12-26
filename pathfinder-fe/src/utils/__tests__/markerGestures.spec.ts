import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { attachMarkerGestures, LONG_PRESS_MS, DOUBLE_CLICK_MS } from '../markerGestures'

function pointer(el: HTMLElement, type: string, pointerType: string) {
  const event = new Event(type, { bubbles: true, cancelable: true })
  Object.assign(event, { pointerType, clientX: 10, clientY: 10 })
  el.dispatchEvent(event)
  return event
}

describe('markerGestures', () => {
  let el: HTMLElement
  let onTap: ReturnType<typeof vi.fn<() => void>>
  let onOpen: ReturnType<typeof vi.fn<() => void>>

  beforeEach(() => {
    vi.useFakeTimers()
    el = document.createElement('div')
    onTap = vi.fn<() => void>()
    onOpen = vi.fn<() => void>()
    attachMarkerGestures(el, { onTap, onOpen })
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  describe('given a touch screen', () => {
    describe('when the marker is tapped', () => {
      it('then it is a tap', () => {
        pointer(el, 'pointerdown', 'touch')
        pointer(el, 'pointerup', 'touch')

        expect(onTap).toHaveBeenCalledOnce()
        expect(onOpen).not.toHaveBeenCalled()
      })
    })

    describe('when the marker is touched', () => {
      it('then the browser does not send the mouse events too, which would stop the zoom of the map', () => {
        const down = pointer(el, 'pointerdown', 'touch')

        expect(down.defaultPrevented).toBe(true)
      })
    })

    describe('when the marker is held', () => {
      it('then the media are opened, without a tap on release', () => {
        pointer(el, 'pointerdown', 'touch')
        vi.advanceTimersByTime(LONG_PRESS_MS)
        pointer(el, 'pointerup', 'touch')

        expect(onOpen).toHaveBeenCalledOnce()
        expect(onTap).not.toHaveBeenCalled()
      })
    })

    describe('when the finger moves (the map is dragged)', () => {
      it('then nothing happens', () => {
        pointer(el, 'pointerdown', 'touch')
        pointer(el, 'pointercancel', 'touch')
        vi.advanceTimersByTime(LONG_PRESS_MS)

        expect(onOpen).not.toHaveBeenCalled()
        expect(onTap).not.toHaveBeenCalled()
      })
    })
  })

  describe('given a mouse', () => {
    describe('when the marker is clicked once', () => {
      it('then it is a tap, after the double click time', () => {
        pointer(el, 'pointerdown', 'mouse')
        pointer(el, 'pointerup', 'mouse')
        expect(onTap).not.toHaveBeenCalled()

        vi.advanceTimersByTime(DOUBLE_CLICK_MS)

        expect(onTap).toHaveBeenCalledOnce()
      })
    })

    describe('when the marker is double clicked', () => {
      it('then the media are opened, without a tap', () => {
        pointer(el, 'pointerdown', 'mouse')
        pointer(el, 'pointerup', 'mouse')
        pointer(el, 'pointerdown', 'mouse')
        pointer(el, 'pointerup', 'mouse')
        vi.advanceTimersByTime(DOUBLE_CLICK_MS)

        expect(onOpen).toHaveBeenCalledOnce()
        expect(onTap).not.toHaveBeenCalled()
      })
    })
  })
})

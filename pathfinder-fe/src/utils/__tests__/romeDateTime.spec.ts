import { describe, expect, it } from 'vitest'
import { fromRomeLocalInput, toRomeLocalInput } from '../romeDateTime'

describe('romeDateTime', () => {
  describe('given an instant in summer time (CEST, +02:00)', () => {
    describe('when it is shown in a datetime-local input', () => {
      it('then it is the wall clock time in Rome', () => {
        expect(toRomeLocalInput('2024-07-14T10:05:00Z')).toBe('2024-07-14T12:05')
      })
    })

    describe('when the input is converted back', () => {
      it('then it is the same instant', () => {
        expect(fromRomeLocalInput('2024-07-14T12:05')).toBe('2024-07-14T10:05:00.000Z')
      })
    })
  })

  describe('given an instant in winter time (CET, +01:00)', () => {
    it('then the offset is one hour, both ways', () => {
      expect(toRomeLocalInput('2024-01-02T23:30:00Z')).toBe('2024-01-03T00:30')
      expect(fromRomeLocalInput('2024-01-03T00:30')).toBe('2024-01-02T23:30:00.000Z')
    })
  })

  describe('given seconds in the input', () => {
    it('then they are kept', () => {
      expect(fromRomeLocalInput('2024-07-14T12:05:42')).toBe('2024-07-14T10:05:42.000Z')
    })
  })

  describe('given no date', () => {
    it('then the input is empty and an empty input gives no instant', () => {
      expect(toRomeLocalInput(null)).toBe('')
      expect(fromRomeLocalInput('')).toBeNull()
      expect(fromRomeLocalInput('not a date')).toBeNull()
    })
  })
})

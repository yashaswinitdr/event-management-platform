import { expect, test } from 'vitest'
import { hasFilters, pageLink, pageNumber, searchProblem, toQuery } from './search'

const params = (text: string) => new URLSearchParams(text)

test('empty fields are not sent to the API', () => {
  expect(toQuery(params('q=+jazz+&location=&category=&from='))).toEqual({ q: 'jazz', page: 0, size: 10 })
  expect(hasFilters(params('q=&page=2'))).toBe(false)
})

test('page 1 on screen is page 0 in the API, and nonsense becomes page 1', () => {
  expect(toQuery(params('page=3')).page).toBe(2)
  expect(['0', '-1', 'abc', '1.5'].map((page) => pageNumber(params(`page=${page}`)))).toEqual([1, 1, 1, 1])
})

test('changing the page keeps the filters', () => {
  expect(pageLink(params('q=jazz&page=1'), 2)).toBe('?q=jazz&page=2')
})

test('errors use the field names people see', () => {
  expect(searchProblem({ from: 'has an invalid format' })).toBe('From date has an invalid format')
  expect(searchProblem()).toContain('try again')
})

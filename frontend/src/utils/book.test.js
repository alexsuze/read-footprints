import { test } from 'node:test'
import assert from 'node:assert/strict'
import { bookState, clampPage, normalizeDate, readingDay, wordCountText } from './book.js'

test('bookState', () => {
  assert.equal(bookState({ read: true, reading: false }), 'read')
  assert.equal(bookState({ read: false, reading: true }), 'reading')
  assert.equal(bookState({ read: false }), 'unread')
})

test('readingDay 開書當天是第 1 天', () => {
  assert.equal(readingDay('2026-11-06', '2026-11-06'), 1)
  assert.equal(readingDay('2026-10-31', '2026-11-06'), 7)
  assert.equal(readingDay(null, '2026-11-06'), null)
})

test('clampPage', () => {
  assert.equal(clampPage('3', 12), 3)
  assert.equal(clampPage('99', 12), 12)
  assert.equal(clampPage('0', 12), 1)
  assert.equal(clampPage('-5', 12), 1)
  assert.equal(clampPage('2.6', 12), 3)
  assert.equal(clampPage('abc', 12), null)
  assert.equal(clampPage('', 12), null)
})

test('wordCountText：空白 / 0 版式 / 千分位', () => {
  assert.equal(wordCountText(null), '—')
  assert.equal(wordCountText(undefined), '—')
  assert.equal(wordCountText(0), '版式')
  assert.equal(wordCountText(123456), '123,456')
  assert.equal(wordCountText(123456, ' 字'), '123,456 字')
})

test('normalizeDate：各種寫法轉成 yyyy-MM-dd', () => {
  assert.equal(normalizeDate('2026/12/21'), '2026-12-21')
  assert.equal(normalizeDate('2026.1.5'), '2026-01-05')
  assert.equal(normalizeDate(' 2026 12 21 '), '2026-12-21')
  assert.equal(normalizeDate('2026年12月21日'), '2026-12-21')
  assert.equal(normalizeDate('20261221'), '2026-12-21')
  assert.equal(normalizeDate('2026-12-21'), '2026-12-21')
  assert.equal(normalizeDate('2026/3'), '2026-03')
  assert.equal(normalizeDate('2026年3月'), '2026-03')
  assert.equal(normalizeDate('2026'), '2026')
  assert.equal(normalizeDate(''), '')
  // 看不懂或不存在的日期原樣保留
  assert.equal(normalizeDate('2026/2/30'), '2026/2/30')
  assert.equal(normalizeDate('2026/13/1'), '2026/13/1')
  assert.equal(normalizeDate('民國115年'), '民國115年')
  assert.equal(normalizeDate('26/12/21'), '26/12/21')
})

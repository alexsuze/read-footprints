// 書的閱讀狀態：未讀 → 閱讀中（開書）→ 已讀；放棄 = 回到未讀

export const STATE_LABELS = { unread: '未讀', reading: '閱讀中', read: '已讀' }

export const bookState = b => (b.read ? 'read' : b.reading ? 'reading' : 'unread')

// 開書第幾天（開書當天算第 1 天）
export function readingDay (since, today) {
  if (!since) return null
  return Math.round((Date.parse(today) - Date.parse(since)) / 86400000) + 1
}

// 翻頁輸入：轉成 1..pages 的整數，不是數字回傳 null
export function clampPage (value, pages) {
  const n = Math.round(Number(String(value).trim()))
  if (!String(value).trim() || !Number.isFinite(n)) return null
  return Math.min(Math.max(n, 1), Math.max(pages, 1))
}

// 字數顯示：沒填 → —；0 → 版式（電子書是圖片輸出，無法計算字數）；其他加千分位
export function wordCountText (n, unit = '') {
  if (n == null || n === '') return '—'
  if (n === 0) return '版式'
  return `${n.toLocaleString()}${unit}`
}

// 出版日期整理成 yyyy-MM-dd（輸入完離開欄位時套用）：
// 2026/12/21、2026.12.21、2026 12 21、2026年12月21日、20261221 → 2026-12-21；只有年月 → 2026-12；只有年 → 2026
// 月份補 0；日期不存在（例如 2026/2/30）或看不懂的格式就原樣保留，讓人自己修
export function normalizeDate (value) {
  const s = String(value ?? '').trim()
  if (!s) return ''
  const compact = s.match(/^(\d{4})(\d{2})(\d{2})$/)
  const parts = compact ? compact.slice(1) : s.replace(/[年月]/g, '-').replace(/日$/, '').split(/[-/.\s]+/).filter(Boolean)
  if (!parts.every(p => /^\d+$/.test(p)) || parts.length > 3 || parts[0].length !== 4) return s
  const [y, m, d] = parts.map(Number)
  const pad = n => String(n).padStart(2, '0')
  if (parts.length === 1) return String(y)
  if (m < 1 || m > 12) return s
  if (parts.length === 2) return `${y}-${pad(m)}`
  if (d < 1 || d > new Date(y, m, 0).getDate()) return s
  return `${y}-${pad(m)}-${pad(d)}`
}

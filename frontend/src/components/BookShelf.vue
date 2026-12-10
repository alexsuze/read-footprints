<template>
  <p v-if="!books.length" class="text-secondary text-center py-5 mb-0"><slot name="empty">{{ emptyText }}</slot></p>
  <div v-else class="shelves">
    <div v-for="(row, i) in rows" :key="i" class="shelf">
      <span class="bookend" aria-hidden="true"></span>
      <div
        v-for="book in row"
        :key="book.id"
        class="spine-slot"
        :style="{ width: `${spineWidth(book.word_count)}px` }"
      >
        <div class="book" :style="{ height: `${spineHeight(book.title)}px` }">
          <button
            type="button"
            class="spine"
            :class="{ read: book.read }"
            :title="book.title"
            :style="{ backgroundColor: spineColor(book), color: spineInk(spineColor(book)) }"
            @click="$emit('select', book)"
          >
            <span class="spine-title">{{ book.title }}</span>
          </button>
          <span v-for="(tag, t) in tags(book)" :key="tag.text" class="spine-tag" :class="tag.cls" :style="{ top: `${t * 19}px` }">{{ tag.text }}</span>
        </div>
        <span v-if="caption" class="spine-caption">{{ caption(book) }}</span>
      </div>
      <span class="bookend" aria-hidden="true"></span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { spineColor, spineHeight, spineInk, spineWidth } from '../utils/spine'

// 總覽與圖書館共用（規劃書第 3 節）。點書直接 select，由頁面攤開書籍（維護、借書按鈕都在攤開頁）
const props = defineProps({
  books: { type: Array, required: true },
  perRow: { type: Number, default: 10 },
  emptyText: { type: String, default: '這個書架還沒有書' },
  caption: { type: Function, default: null } // 書下方的小字（總覽閱讀中顯示「第 N 天」）
})
defineEmits(['select'])

// 書脊上方的標籤，由上往下疊：借出、閱讀中（只有書主會拿到 reading）、完讀、已擁有（看管理員書架時）
function tags (book) {
  const list = []
  if (book.loan?.status === 'lent') list.push({ text: '借出', cls: 'lent' })
  if (book.reading) list.push({ text: '閱讀中', cls: 'reading' })
  if (book.read) list.push({ text: '完讀', cls: 'done' })
  if (book.owned) list.push({ text: '已擁有', cls: 'owned' })
  return list
}

const rows = computed(() => {
  const out = []
  for (let i = 0; i < props.books.length; i += props.perRow) out.push(props.books.slice(i, i + props.perRow))
  return out
})
</script>

<style scoped>
/* 書架長度跟著書走，上下排列置中 */
.shelves {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 44px;
  margin-bottom: 40px;
}
.shelf {
  display: flex;
  align-items: flex-end;
  gap: 5px;
  max-width: 100%;
  min-height: 196px;
  position: relative;
}
/* 底板 */
.shelf::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: -12px;
  height: 12px;
  border-radius: 1px 1px 3px 3px;
  background:
    repeating-linear-gradient(92deg, rgba(60, 35, 15, .1) 0 2px, transparent 2px 9px),
    linear-gradient(180deg, #A07D57 0%, #8B6B4A 55%, #6E5338 100%);
  box-shadow: 0 12px 14px -8px rgba(60, 40, 20, .5), inset 0 1px 0 rgba(255, 255, 255, .3);
}
/* 兩側擋板，比書略矮，高書才露得出來 */
.bookend {
  flex: none;
  width: 18px;
  height: 158px;
  border-radius: 5px 5px 0 0;
  background:
    repeating-linear-gradient(90deg, rgba(60, 35, 15, .13) 0 1px, transparent 1px 4px, rgba(255, 235, 205, .07) 4px 5px, transparent 5px 7px),
    linear-gradient(90deg, #A07D57 0%, #8B6B4A 45%, #6E5338 100%);
  box-shadow: 0 -1px 0 rgba(255, 255, 255, .22) inset, 2px 1px 4px rgba(60, 40, 20, .3);
}

/* 位置與抽出動畫放外層，已讀的灰階只作用在書脊本體，完讀標籤保持綠色 */
.spine-slot { flex: 0 1 auto; min-width: 18px; position: relative; }
.book { position: relative; transition: transform .18s; }
.spine-slot:hover .book { transform: translateY(-18px) translateX(-1px); }

.spine {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  padding: 26px 0 22px;
  border: 0;
  border-radius: 3px 3px 1px 1px;
  position: relative;
  overflow: hidden;
  cursor: pointer;
  background-image: linear-gradient(90deg, rgba(0, 0, 0, .28) 0%, rgba(0, 0, 0, .08) 10%, rgba(255, 255, 255, .14) 22%, rgba(255, 255, 255, 0) 45%, rgba(0, 0, 0, .05) 75%, rgba(0, 0, 0, .3) 100%);
  box-shadow: 1px 0 0 rgba(0, 0, 0, .25), 2px 2px 3px rgba(0, 0, 0, .25), inset 0 1px 0 rgba(255, 255, 255, .25);
  transition: box-shadow .18s;
}
.spine-slot:hover .spine { box-shadow: 1px 0 0 rgba(0, 0, 0, .25), 6px 10px 12px rgba(0, 0, 0, .3), inset 0 1px 0 rgba(255, 255, 255, .25); }
.spine:focus-visible { outline: 2px solid var(--rf-ink); outline-offset: 1px; }
.spine::before, .spine::after {
  content: "";
  position: absolute;
  left: 4px;
  right: 4px;
  height: 1px;
  background: currentColor;
  opacity: .5;
  box-shadow: 0 3px 0 currentColor;
}
.spine::before { top: 11px; }
.spine::after { bottom: 13px; }
.spine.read { filter: saturate(.25) brightness(.85) contrast(.95); }

.spine-title {
  writing-mode: vertical-rl;
  max-height: 100%;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-family: var(--rf-serif);
  font-weight: 600;
  font-size: 12px;
  letter-spacing: 2px;
}

.spine-tag {
  position: absolute;
  inset: 0 0 auto;
  padding: 3px 0;
  border-radius: 3px 3px 0 0;
  background: var(--rf-matcha);
  color: #fff;
  font-size: 10px;
  text-align: center;
  letter-spacing: 2px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, .3);
  pointer-events: none;
  overflow: hidden;
  white-space: nowrap;
}

.spine-tag + .spine-tag { border-radius: 0; }
.spine-tag.lent { background: #8E3B2F; z-index: 1; }
.spine-tag.reading { background: var(--rf-wood); letter-spacing: 0; }
.spine-tag.owned { background: #3F6475; letter-spacing: 0; }
.spine-caption { position: absolute; left: 50%; top: calc(100% + 16px); transform: translateX(-50%); font-size: 11px; color: var(--rf-ink-2); white-space: nowrap; }


@media (max-width: 767.98px) {
  .shelf { gap: 3px; }
  .bookend { width: 12px; }
}
</style>

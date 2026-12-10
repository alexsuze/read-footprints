<template>
  <p v-if="!books.length" class="text-secondary text-center py-5 mb-0">{{ emptyText }}</p>
  <div v-else class="row g-3 row-cols-1 row-cols-sm-2 row-cols-lg-3 row-cols-xxl-4">
    <div v-for="b in books" :key="b.id" class="col">
      <button type="button" class="card h-100 w-100 text-start p-0 book-card" :aria-label="`攤開《${b.title}》`" @click="$emit('select', b)">
        <div class="card-body">
          <!-- 狀態在卡片左上角（書封外面） -->
          <div class="d-flex gap-1 mb-2">
            <span class="pill" :class="`pill-state-${bookState(b)}`">{{ STATE_LABELS[bookState(b)] }}</span>
            <span v-if="b.loan?.status === 'lent'" class="pill pill-lent">借出</span>
            <span v-if="b.owned" class="pill pill-owned">已擁有</span>
          </div>
          <div class="d-flex gap-3">
            <img v-if="b.thumb" :src="b.thumb" alt="" class="cover" loading="lazy">
            <span v-else class="cover blank rf-serif" :style="{ backgroundColor: spineColor(b), color: spineInk(spineColor(b)) }" aria-hidden="true">{{ b.title.slice(0, 1) }}</span>
            <div class="min-w-0">
              <div class="title">{{ b.title }}</div>
              <div v-if="b.authors?.length" class="small text-truncate"><span class="text-secondary">作者</span> {{ b.authors.join('、') }}</div>
              <div v-if="b.translators?.length" class="small text-truncate"><span class="text-secondary">譯者</span> {{ b.translators.join('、') }}</div>
              <div class="small text-truncate"><span class="text-secondary">分類</span> {{ b.category_name || '未分類' }}</div>
            </div>
          </div>
        </div>
      </button>
    </div>
  </div>
</template>

<script setup>
import { bookState, STATE_LABELS } from '../utils/book'
import { spineColor, spineInk } from '../utils/spine'

// 圖書館的網格模式（2026-12-09，仿願望清單卡片）：書封縮圖、書名、作者、譯者、分類，狀態在左上角。點卡片攤開書籍
// 每排：寬螢幕 4、桌機 3、平板 2、手機 1
defineProps({
  books: { type: Array, required: true },
  emptyText: { type: String, default: '這個書架還沒有書' }
})
defineEmits(['select'])
</script>

<style scoped>
.book-card { border: 1px solid var(--rf-line); background: var(--rf-card); color: var(--rf-ink); transition: box-shadow .15s, transform .15s; }
.book-card:hover { box-shadow: 0 4px 12px rgba(60, 40, 20, .12); transform: translateY(-1px); }
.book-card:focus-visible { outline: 2px solid var(--rf-ink); outline-offset: 2px; }
.cover { flex: none; width: 60px; height: 86px; object-fit: cover; border-radius: 3px; box-shadow: 1px 2px 4px rgba(43, 42, 40, .25); background: var(--rf-paper-2); }
.cover.blank { display: inline-flex; align-items: center; justify-content: center; font-size: 22px; }
.min-w-0 { min-width: 0; }
.title { font-family: var(--rf-serif); font-weight: 600; line-height: 1.35; margin-bottom: 4px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
</style>

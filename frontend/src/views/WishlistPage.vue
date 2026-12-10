<template>
  <div class="d-flex flex-wrap align-items-center gap-2 gap-md-3 mb-3">
    <h1 class="h3 mb-0">願望清單</h1>
    <span class="text-secondary small me-auto">共 {{ wishes.length }} 本<template v-if="priced"> · 預計 {{ money(total) }}</template></span>
    <button type="button" class="btn btn-primary text-nowrap" @click="openForm(null)"><i class="bi bi-plus-lg me-1"></i>新增願望</button>
  </div>

  <div v-if="wishes.length" class="d-flex flex-wrap gap-2 mb-3">
    <input v-model="keyword" type="search" class="form-control search" placeholder="搜尋書名、作者、出版社、分類" aria-label="搜尋願望">
    <select v-model="sort" class="form-select w-auto" aria-label="排序">
      <option v-for="s in SORTS" :key="s.value" :value="s.value">{{ s.label }}</option>
    </select>
  </div>

  <p v-if="loaded && !wishes.length" class="text-secondary text-center py-5">還沒有想買的書，按「新增願望」記下第一本。</p>
  <p v-else-if="loaded && !shown.length" class="text-secondary text-center py-5">找不到符合的願望</p>

  <div class="row g-3">
    <div v-for="w in shown" :key="w.id" class="col-12 col-lg-6">
      <section class="card h-100 wish">
        <div class="card-body d-flex gap-3">
          <!-- 有書封顯示縮圖，沒有（或讀不了的格式）才用書名色塊 -->
          <img v-if="w.thumb" :src="w.thumb" alt="" class="swatch cover" loading="lazy">
          <span v-else class="swatch rf-serif" :style="{ backgroundColor: spineColor(w), color: spineInk(spineColor(w)) }" aria-hidden="true">{{ w.title.slice(0, 1) }}</span>
          <div class="flex-grow-1 min-w-0">
            <div class="d-flex align-items-start gap-2">
              <h2 class="h6 mb-1 title">{{ w.title }}</h2>
              <span class="price ms-auto text-nowrap">{{ w.price != null ? money(w.price) : '—' }}</span>
            </div>
            <div class="small text-secondary text-truncate">
              {{ [w.authors?.join('、'), w.publisher, w.category_name || '未分類'].filter(Boolean).join(' · ') }}
            </div>
            <div class="small text-secondary">加入 {{ addedText(w) }}</div>
            <div class="d-flex flex-wrap gap-2 mt-2">
              <a v-if="safeUrl(w.buy_url)" :href="safeUrl(w.buy_url)" target="_blank" rel="noopener noreferrer" class="btn btn-sm btn-outline-primary text-nowrap"><i class="bi bi-box-arrow-up-right me-1"></i>前往購買</a>
              <button type="button" class="btn btn-sm btn-primary text-nowrap" @click="openPurchase(w)"><i class="bi bi-bag-check me-1"></i>買到了</button>
              <button type="button" class="btn btn-sm btn-outline-primary text-nowrap" @click="openForm(w)">編輯</button>
              <button type="button" class="btn btn-sm btn-outline-danger text-nowrap ms-auto" @click="remove(w)">刪除</button>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>

  <BookForm v-if="formOpen" :book="editing" :categories="categories" :mode="formMode" @close="formOpen = false" @saved="onSaved" @categories-changed="loadCategories" />
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '../api/http'
import BookForm from '../components/BookForm.vue'
import { toast } from '../components/AppToast.vue'
import { money } from '../utils/chart'
import { spineColor, spineInk } from '../utils/spine'

// 願望清單（2026-12-09）：想買的書，只有自己看得到。「買到了」帶著資料開新增書籍表單（價格可改），存成書後願望刪掉
const SORTS = [
  { value: 'created_desc', label: '加入日期（新到舊）' },
  { value: 'created_asc', label: '加入日期（舊到新）' },
  { value: 'price_asc', label: '價格（低到高）' },
  { value: 'price_desc', label: '價格（高到低）' },
  { value: 'title', label: '書名' }
]

const wishes = ref([])
const loaded = ref(false)
const categories = ref([])
const keyword = ref('')
const sort = ref('created_desc')
const formOpen = ref(false)
const formMode = ref('wish')
const editing = ref(null)

const priced = computed(() => wishes.value.some(w => w.price != null))
const total = computed(() => wishes.value.reduce((s, w) => s + (w.price || 0), 0))

const shown = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  const list = wishes.value.filter(w => !k || [w.title, ...(w.authors || []), w.publisher, w.category_name]
    .some(v => v && v.toLowerCase().includes(k)))
  const price = w => (w.price == null ? null : w.price)
  const by = {
    created_desc: (a, b) => b.created_at.localeCompare(a.created_at),
    created_asc: (a, b) => a.created_at.localeCompare(b.created_at),
    // 沒填價格的排最後
    price_asc: (a, b) => (price(a) ?? Infinity) - (price(b) ?? Infinity),
    price_desc: (a, b) => (price(b) ?? -Infinity) - (price(a) ?? -Infinity),
    title: (a, b) => a.title.localeCompare(b.title, 'zh-Hant')
  }[sort.value]
  return [...list].sort(by)
})

const safeUrl = url => (/^https?:\/\//i.test(url || '') ? url : '')

// 「加入 2026-11-30（9 天前）」
function addedText (w) {
  const date = new Date(w.created_at)
  const days = Math.floor((Date.now() - date.getTime()) / 86400000)
  return `${date.toLocaleDateString('sv')}（${days <= 0 ? '今天' : `${days} 天前`}）`
}

async function load () {
  wishes.value = (await http.get('/wishes')).data
  loaded.value = true
}

function openForm (w) {
  editing.value = w
  formMode.value = 'wish'
  formOpen.value = true
}

function openPurchase (w) {
  editing.value = w
  formMode.value = 'purchase'
  formOpen.value = true
}

function onSaved () {
  formOpen.value = false
  load()
}

// 例如版權到期買不到了，直接從清單刪掉
async function remove (w) {
  if (!window.confirm(`從願望清單刪除《${w.title}》？`)) return
  await http.delete(`/wishes/${w.id}`)
  toast('已刪除')
  load()
}

async function loadCategories () {
  categories.value = (await http.get('/categories')).data
}

onMounted(() => {
  load()
  loadCategories()
})
</script>

<style scoped>
.search { max-width: 320px; }
.swatch { flex: none; width: 52px; height: 74px; border-radius: 3px; display: inline-flex; align-items: center; justify-content: center; font-size: 20px; box-shadow: 1px 2px 4px rgba(43, 42, 40, .25); }
.swatch.cover { object-fit: cover; background: var(--rf-paper-2); }
.min-w-0 { min-width: 0; }
.title { font-family: var(--rf-serif); font-size: 16px; }
.price { font-family: var(--rf-serif); color: var(--rf-wood); }
</style>

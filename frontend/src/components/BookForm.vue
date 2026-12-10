<template>
  <Teleport to="body">
    <div class="modal-backdrop show"></div>
    <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" :aria-label="heading" @keydown.esc="$emit('close')">
      <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <form class="modal-content" @submit.prevent="save">
          <div class="modal-header">
            <h2 class="modal-title h5">{{ heading }}</h2>
            <button type="button" class="btn-close" aria-label="關閉" @click="$emit('close')"></button>
          </div>
          <div class="modal-body">
            <div class="row g-3">
              <div class="col-md-8">
                <label class="form-label" for="bf-title">書名（必填）</label>
                <input id="bf-title" v-model="form.title" class="form-control" required maxlength="200">
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-isbn">ISBN</label>
                <input id="bf-isbn" v-model="form.isbn" class="form-control">
              </div>
              <div class="col-md-6">
                <label class="form-label" for="bf-authors">作者（多位用逗號分隔）</label>
                <input id="bf-authors" v-model="form.authors" class="form-control">
              </div>
              <div class="col-md-6">
                <label class="form-label" for="bf-translators">譯者（多位用逗號分隔）</label>
                <input id="bf-translators" v-model="form.translators" class="form-control">
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-publisher">出版社</label>
                <input id="bf-publisher" v-model="form.publisher" class="form-control">
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-publish-date">出版日期</label>
                <input id="bf-publish-date" v-model="form.publish_date" class="form-control" placeholder="yyyy-MM-dd" aria-describedby="bf-publish-date-help" @blur="form.publish_date = normalizeDate(form.publish_date)">
                <div id="bf-publish-date-help" class="form-text">輸入 2026/12/21 等寫法會自動轉成 2026-12-21</div>
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-category">分類</label>
                <SearchSelect id="bf-category" v-model="form.category_id" :options="categoryOptions" :create-label="auth.isAdmin ? '新增分類' : '找不到？申請新分類'" @create="createCategory" />
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-words">字數</label>
                <input id="bf-words" v-model.number="form.word_count" type="number" min="0" class="form-control" aria-describedby="bf-words-help">
                <div id="bf-words-help" class="form-text">版式電子書（圖片輸出）無法計算字數時填 0</div>
              </div>
              <div v-if="!isWish" class="col-md-4">
                <span id="bf-state-label" class="form-label d-block">閱讀狀態</span>
                <div class="btn-group w-100" role="group" aria-labelledby="bf-state-label">
                  <button v-for="(label, key) in STATE_LABELS" :key="key" type="button" class="btn btn-outline-primary" :class="{ active: state === key }" :aria-pressed="state === key" @click="state = key">{{ label }}</button>
                </div>
              </div>
              <div v-if="!isWish && state !== 'unread'" class="col-md-4">
                <label class="form-label" for="bf-since">開書日期</label>
                <input id="bf-since" v-model="form.reading_since" type="date" class="form-control" :max="today">
              </div>
              <div v-if="!isWish && state === 'read'" class="col-md-4">
                <label class="form-label" for="bf-read-date">完讀日期</label>
                <input id="bf-read-date" v-model="form.read_date" type="date" class="form-control">
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-price">{{ isWish ? '價格' : '購買金額' }}</label>
                <input id="bf-price" v-model.number="form.price" type="number" min="0" class="form-control" :aria-describedby="isPurchase ? 'bf-price-help' : undefined">
                <div v-if="isPurchase" id="bf-price-help" class="form-text">願望上的價格是 {{ wishPriceText }}，可以改成實際買的價格</div>
              </div>
              <div v-if="!isWish" class="col-md-4">
                <label class="form-label" for="bf-buy-date">購買日期</label>
                <input id="bf-buy-date" v-model="form.buy_date" type="date" class="form-control">
              </div>
              <div class="col-md-4">
                <label class="form-label" for="bf-buy-url">購買連結</label>
                <input id="bf-buy-url" v-model="form.buy_url" type="url" class="form-control">
              </div>
              <div class="col-12 d-flex gap-3 align-items-center">
                <img v-if="cover" :src="cover" alt="書封預覽" class="cover-preview">
                <div>
                  <label class="form-label d-block" for="bf-cover">書封</label>
                  <input id="bf-cover" type="file" accept="image/*" class="form-control" @change="pickCover">
                  <button v-if="cover" type="button" class="btn btn-sm btn-link text-danger px-0" @click="removeCover">移除書封</button>
                </div>
              </div>
            </div>
          </div>
          <div class="modal-footer">
            <button v-if="book && !isPurchase && !isCopy" type="button" class="btn btn-outline-danger me-auto" :disabled="saving" @click="remove">刪除</button>
            <button type="button" class="btn btn-outline-primary" @click="$emit('close')">取消</button>
            <button type="submit" class="btn btn-primary" :disabled="saving">{{ isPurchase ? '加入書庫' : isCopy ? '加入我的書庫' : '儲存' }}</button>
          </div>
        </form>
      </div>
    </div>
    <CategoryRequestDialog v-if="requesting !== null" :initial-name="requesting" @close="requesting = null" @sent="requesting = null" />
  </Teleport>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import http from '../api/http'
import { toast } from './AppToast.vue'
import { bookState, normalizeDate, STATE_LABELS } from '../utils/book'
import SearchSelect from './SearchSelect.vue'
import CategoryRequestDialog from './CategoryRequestDialog.vue'
import { useAuthStore } from '../stores/auth'
import { compressImage } from '../utils/image'

// 新增 / 維護書籍（規劃書 4.3）。book 為 null 時是新增
// mode（2026-12-09 願望清單）：
// - book：書籍（預設）
// - wish：新增 / 編輯願望，沒有閱讀狀態與購買日期，存到 /wishes；存檔前檢查書庫與願望有沒有同一本
// - purchase：願望「買到了」，book 傳願望，帶入它的資料與書封，購買日期預設今天、價格可改，存成書並刪掉願望
// - copy（2026-12-10）：加入我的書庫，book 傳管理員書架的書，帶入書目資料、分類與書封（不帶閱讀狀態與購買資料），存成自己的新書
const props = defineProps({
  book: { type: Object, default: null },
  categories: { type: Array, default: () => [] },
  mode: { type: String, default: 'book' }
})
// categories-changed：管理員在分類下拉直接新增了分類，請頁面重抓分類
const emit = defineEmits(['close', 'saved', 'categories-changed'])

const b = props.book
const isWish = props.mode === 'wish'
const isPurchase = props.mode === 'purchase'
const isCopy = props.mode === 'copy'
const auth = useAuthStore()
// 不是自己的書（加入我的書庫）時，購買、閱讀相關欄位不帶過來
const mine = b && !isCopy ? b : null
const heading = computed(() => {
  if (isPurchase) return '買到了：加入書庫'
  if (isCopy) return '加入我的書庫'
  if (isWish) return b ? '編輯願望' : '新增願望'
  return b ? '維護書籍' : '新增書籍'
})
const categoryOptions = computed(() => [{ value: '', label: '未分類' }, ...props.categories.map(c => ({ value: c.id, label: c.name }))])
const wishPriceText = b?.price != null ? `$${b.price.toLocaleString()}` : '沒有填'
const form = reactive({
  title: b?.title ?? '',
  isbn: b?.isbn ?? '',
  authors: (b?.authors ?? []).join(', '),
  translators: (b?.translators ?? []).join(', '),
  publisher: b?.publisher ?? '',
  publish_date: b?.publish_date ?? '',
  // 加入我的書庫：管理員那本的分類是共用分類才帶過來
  category_id: (isCopy && !props.categories.some(c => c.id === b.category_id) ? '' : b?.category_id) ?? '',
  word_count: b?.word_count ?? '',
  read_date: mine?.read_date ?? '',
  reading_since: mine?.reading_since ?? '',
  price: mine?.price ?? '',
  buy_date: isPurchase ? new Date().toLocaleDateString('sv') : mine?.buy_date ?? '',
  buy_url: mine?.buy_url ?? ''
})
// 未讀 → 閱讀中（開書）→ 已讀；切回未讀 = 放棄，清掉開書日期
const today = new Date().toLocaleDateString('sv')
const state = ref(mine && !isPurchase ? bookState(mine) : 'unread')
watch(state, s => {
  if (s === 'reading' && !form.reading_since) form.reading_since = today
  if (s === 'read' && !form.read_date) form.read_date = today
})
const cover = ref('')
let coverChanged = false
const saving = ref(false)

const list = text => text.split(/[,，、]/).map(s => s.trim()).filter(Boolean)
const orNull = v => (v === '' ? null : v)

async function pickCover (e) {
  const file = e.target.files[0]
  if (!file) return
  try {
    cover.value = await compressImage(file)
    coverChanged = true
  } catch {
    toast('無法讀取這張圖片', 'danger')
  }
}

function removeCover () {
  cover.value = ''
  coverChanged = true
}

// 重複檢查：書庫或願望清單已經有同書名 / 同 ISBN 時問要不要照樣存（不擋）
async function confirmDuplicates () {
  if (!isWish && !isPurchase) return true
  const params = { title: form.title, isbn: form.isbn, exclude: b?.id }
  const { data } = await http.get('/wishes/duplicates', { params, silent: true }).catch(() => ({ data: { books: [], wishes: [] } }))
  const lines = [
    ...data.books.map(x => `書庫已經有《${x.title}》`),
    ...(isPurchase ? [] : data.wishes.map(x => `願望清單已經有《${x.title}》`))
  ]
  return !lines.length || window.confirm(`${lines.join('\n')}\n\n仍要${isPurchase ? '加入書庫' : '儲存'}嗎？`)
}

// 分類下拉找不到時：管理員直接新增並選用；一般使用者開申請視窗（申請不綁書，這本先存未分類）
const requesting = ref(null)
async function createCategory (name) {
  if (!auth.isAdmin) {
    requesting.value = name
    return
  }
  const { data } = await http.post('/categories', { name })
  toast(`已新增分類「${data.name}」`)
  emit('categories-changed')
  form.category_id = data.id
}

async function save () {
  form.publish_date = normalizeDate(form.publish_date) // 直接按 Enter 送出時也整理一次
  if (!(await confirmDuplicates())) return
  const body = {
    ...form,
    authors: list(form.authors),
    translators: list(form.translators),
    word_count: orNull(form.word_count),
    price: orNull(form.price),
    read: state.value === 'read',
    reading: state.value === 'reading',
    read_date: state.value === 'read' ? form.read_date || today : '',
    reading_since: state.value === 'unread' ? null : form.reading_since || null,
    cover: coverChanged ? cover.value : null // null = 不動書封
  }
  saving.value = true
  try {
    if (isPurchase) {
      await http.post(`/wishes/${b.id}/purchase`, body)
      toast(`《${form.title}》已加入書庫`)
    } else if (isCopy) {
      await http.post('/books', body)
      toast(`《${form.title}》已加入我的書庫`)
    } else if (isWish) {
      if (b) await http.put(`/wishes/${b.id}`, body)
      else await http.post('/wishes', body)
      toast('已儲存願望')
    } else {
      if (b) await http.put(`/books/${b.id}`, body)
      else await http.post('/books', body)
      toast('已儲存')
    }
    emit('saved')
  } finally {
    saving.value = false
  }
}

async function remove () {
  if (!window.confirm(isWish ? `從願望清單刪除《${b.title}》？` : `確定刪除《${b.title}》？刪除後無法復原。`)) return
  saving.value = true
  try {
    await http.delete(isWish ? `/wishes/${b.id}` : `/books/${b.id}`)
    toast('已刪除')
    emit('saved')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  if (!b) return
  // 願望與買到了都讀願望的書封；買到了沒換書封時後端會沿用
  const { data } = await http.get(isWish || isPurchase ? `/wishes/${b.id}` : `/books/${b.id}`, { silent: true })
  if (!coverChanged) cover.value = data.cover || ''
  // 加入我的書庫：書封要跟著存一份到自己的書
  if (isCopy && cover.value) coverChanged = true
})
</script>

<style scoped>
.cover-preview { width: 84px; height: 120px; object-fit: cover; border-radius: 3px; box-shadow: 1px 2px 4px rgba(0, 0, 0, .25); }
</style>

<template>
  <div class="d-flex flex-column gap-3" style="max-width: 720px">
    <!-- 分類轉換（管理員，一次性）：改版前每人各自的分類 → 共用分類 -->
    <div v-if="auth.isAdmin && plan.length" class="card border-warning">
      <div class="card-body">
        <h2 class="h6">分類轉換（一次性）</h2>
        <p class="small mb-2">
          分類改成全站共用。下面是改版前各帳號自己的分類，確認後會這樣處理：
          <span class="pill pill-active">變共用</span> 你的分類直接成為共用分類；
          <span class="pill pill-state-unread">併入</span> 與共用分類同名（不分大小寫），書改用共用分類；
          <span class="pill pill-pending">轉申請</span> 共用分類沒有的，轉成分類申請等你審核，期間那些書先顯示未分類，核准後自動歸回。
        </p>
        <div class="table-responsive">
          <table class="table table-sm align-middle mb-2">
            <thead><tr><th>帳號</th><th>分類</th><th class="text-end">書</th><th class="text-end">願望</th><th>處理</th></tr></thead>
            <tbody>
              <tr v-for="p in plan" :key="p.category_id">
                <td>{{ p.user_name }}<span v-if="p.admin" class="small text-secondary">（你）</span></td>
                <td>{{ p.name }}</td>
                <td class="text-end">{{ p.books }}</td>
                <td class="text-end">{{ p.wishes }}</td>
                <td><span class="pill" :class="PLAN_ACTIONS[p.action].cls">{{ PLAN_ACTIONS[p.action].label }}</span></td>
              </tr>
            </tbody>
          </table>
        </div>
        <button type="button" class="btn btn-primary" :disabled="migrating" @click="migrate">確認轉換</button>
      </div>
    </div>

    <!-- 待審核申請（管理員） -->
    <div v-if="auth.isAdmin && pending.length" class="card">
      <div class="card-body">
        <h2 class="h6">待審核的分類申請</h2>
        <ul class="list-group list-group-flush">
          <li v-for="r in pending" :key="r.id" class="list-group-item bg-transparent px-0">
            <div class="d-flex flex-wrap align-items-center gap-2">
              <span class="fw-medium">{{ r.name }}</span>
              <span class="small text-secondary">{{ r.user_name }} · {{ when(r.created_at) }}</span>
              <div v-if="rejecting !== r.id" class="ms-auto d-flex gap-2">
                <button type="button" class="btn btn-sm btn-primary" :disabled="busy" @click="approve(r)">核准</button>
                <button type="button" class="btn btn-sm btn-outline-danger" :disabled="busy" @click="startReject(r)">拒絕</button>
              </div>
            </div>
            <div v-if="r.note" class="small text-secondary mt-1">{{ r.note }}<span v-if="r.migrated">（{{ r.book_ids.length }} 本書、{{ r.wish_ids.length }} 個願望等著歸回）</span></div>
            <form v-if="rejecting === r.id" class="d-flex gap-2 mt-2" @submit.prevent="reject(r)">
              <input v-model="reason" class="form-control form-control-sm" maxlength="200" placeholder="拒絕原因（選填），例如：請改用「文學」" aria-label="拒絕原因">
              <button type="submit" class="btn btn-sm btn-danger text-nowrap" :disabled="busy">確定拒絕</button>
              <button type="button" class="btn btn-sm btn-outline-primary text-nowrap" @click="rejecting = null">取消</button>
            </form>
          </li>
        </ul>
      </div>
    </div>

    <!-- 分類清單：管理員可增刪改，一般使用者只看、可申請 -->
    <div class="card">
      <div class="card-body">
        <form v-if="auth.isAdmin" class="d-flex gap-2 mb-3" @submit.prevent="add">
          <input v-model="newName" class="form-control" placeholder="新分類名稱" aria-label="新分類名稱" maxlength="30" required>
          <button type="submit" class="btn btn-primary text-nowrap">新增</button>
        </form>
        <div v-else class="d-flex flex-wrap align-items-center gap-2 mb-2">
          <span class="small text-secondary me-auto">分類是大家共用的，由管理員維護。想要新的分類可以提出申請。</span>
          <button type="button" class="btn btn-primary btn-sm text-nowrap" @click="requesting = ''"><i class="bi bi-plus-lg me-1"></i>申請新分類</button>
        </div>
        <ul class="list-group list-group-flush">
          <li v-for="c in categories" :key="c.id" class="list-group-item bg-transparent d-flex align-items-center gap-2 px-0">
            <template v-if="editing === c.id">
              <input v-model="editName" class="form-control form-control-sm" aria-label="分類名稱" maxlength="30" @keyup.enter="rename(c)">
              <button type="button" class="btn btn-sm btn-primary text-nowrap" @click="rename(c)">儲存</button>
              <button type="button" class="btn btn-sm btn-outline-primary text-nowrap" @click="editing = null">取消</button>
            </template>
            <template v-else>
              <span class="me-auto">{{ c.name }}<span v-if="c.user_id" class="small text-secondary ms-1">（尚未轉換）</span></span>
              <span v-if="counts[c.name]" class="small text-secondary text-nowrap" :title="`完讀率 ${counts[c.name].rate.toFixed(1)}%`">{{ counts[c.name].read }} / {{ counts[c.name].total }} 已讀</span>
              <span v-else-if="countsLoaded" class="small text-secondary text-nowrap">0 本</span>
              <template v-if="auth.isAdmin">
                <button type="button" class="btn btn-sm btn-outline-primary text-nowrap" @click="startEdit(c)">改名</button>
                <button type="button" class="btn btn-sm btn-outline-danger text-nowrap" @click="remove(c)">刪除</button>
              </template>
            </template>
          </li>
          <li v-if="loaded && !categories.length" class="list-group-item bg-transparent text-secondary px-0">還沒有分類</li>
        </ul>
      </div>
    </div>

    <!-- 我的申請（一般使用者） -->
    <div v-if="!auth.isAdmin && mine.length" class="card">
      <div class="card-body">
        <h2 class="h6">我的申請</h2>
        <ul class="list-group list-group-flush">
          <li v-for="r in mine" :key="r.id" class="list-group-item bg-transparent px-0">
            <div class="d-flex flex-wrap align-items-center gap-2">
              <span>{{ r.name }}</span>
              <span class="pill" :class="REQUEST_STATUS[r.status].cls">{{ REQUEST_STATUS[r.status].label }}</span>
              <span class="small text-secondary">{{ when(r.created_at) }}</span>
              <button v-if="r.status === 'pending'" type="button" class="btn btn-sm btn-outline-danger ms-auto" @click="withdraw(r)">撤回</button>
            </div>
            <div v-if="r.status === 'rejected' && r.reason" class="small text-secondary mt-1">原因：{{ r.reason }}</div>
          </li>
        </ul>
      </div>
    </div>

    <CategoryRequestDialog v-if="requesting !== null" :initial-name="requesting" @close="requesting = null" @sent="onSent" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'
import { toast } from './AppToast.vue'
import CategoryRequestDialog from './CategoryRequestDialog.vue'
import { categoryCompletion } from '../utils/stats'

// 分類管理（規劃書 4.6）。2026-12-10 起分類全站共用：
// 管理員新增 / 改名 / 刪除、審核申請、執行一次性的分類轉換；一般使用者只看清單、提出申請、看自己的申請
const PLAN_ACTIONS = {
  shared: { label: '變共用', cls: 'pill-active' },
  merge: { label: '併入', cls: 'pill-state-unread' },
  request: { label: '轉申請', cls: 'pill-pending' }
}
const REQUEST_STATUS = {
  pending: { label: '審核中', cls: 'pill-pending' },
  approved: { label: '已核准', cls: 'pill-active' },
  rejected: { label: '已拒絕', cls: 'pill-disabled' }
}

const auth = useAuthStore()
const categories = ref([])
const loaded = ref(false)
const newName = ref('')
const editing = ref(null)
const editName = ref('')
const busy = ref(false)

async function load () {
  categories.value = (await http.get('/categories')).data
  loaded.value = true
}

// 每個分類的已讀 / 總本數（2026-12-02 新增，只算自己的書），完讀率詳見閱讀統計 → 完讀分析 → 分類完讀率
const books = ref([])
const countsLoaded = ref(false)
const counts = computed(() => Object.fromEntries(categoryCompletion(books.value).map(r => [r.name, r])))

async function loadCounts () {
  const params = { shelf: 'mine', page: 1, size: 5000 }
  books.value = (await http.get('/books', { params, silent: true })).data.items
  countsLoaded.value = true
}

const when = iso => new Date(iso).toLocaleString('sv', { dateStyle: 'short', timeStyle: 'short' })

// ---------- 管理員：分類 ----------
async function add () {
  await http.post('/categories', { name: newName.value })
  newName.value = ''
  await load()
}

function startEdit (c) {
  editing.value = c.id
  editName.value = c.name
}

async function rename (c) {
  await http.put(`/categories/${c.id}`, { name: editName.value })
  editing.value = null
  await load()
}

async function remove (c) {
  const { data: u } = await http.get(`/categories/${c.id}/usage`)
  const others = u.other_users_books ? `（含其他使用者 ${u.other_users_books} 本）` : ''
  const wishes = u.wishes ? `、${u.wishes} 個願望` : ''
  const used = u.books || u.wishes ? `共 ${u.books} 本書${others}${wishes}使用中，刪除後都會變成未分類。` : '目前沒有書使用。'
  if (!window.confirm(`確定刪除「${c.name}」？\n${used}`)) return
  await http.delete(`/categories/${c.id}`)
  toast('已刪除')
  await Promise.all([load(), loadCounts()])
}

// ---------- 管理員：申請審核 ----------
const pending = ref([])
const rejecting = ref(null)
const reason = ref('')

async function loadPending () {
  pending.value = (await http.get('/category-requests/pending')).data
  auth.categoryPendingCount = pending.value.length
}

async function approve (r) {
  busy.value = true
  try {
    await http.post(`/category-requests/${r.id}/approve`)
    toast(`已核准「${r.name}」`)
    await Promise.all([loadPending(), load()])
  } finally {
    busy.value = false
  }
}

function startReject (r) {
  rejecting.value = r.id
  reason.value = ''
}

async function reject (r) {
  busy.value = true
  try {
    await http.post(`/category-requests/${r.id}/reject`, { reason: reason.value })
    rejecting.value = null
    toast(`已拒絕「${r.name}」`)
    await loadPending()
  } finally {
    busy.value = false
  }
}

// ---------- 管理員：分類轉換 ----------
const plan = ref([])
const migrating = ref(false)

async function loadPlan () {
  plan.value = (await http.get('/categories/migration')).data
}

async function migrate () {
  if (!window.confirm('確定照上表轉換？轉換後無法還原。')) return
  migrating.value = true
  try {
    const { data } = await http.post('/categories/migration')
    toast(`轉換完成：${data.shared} 個變共用、${data.merged} 個併入、${data.requested} 個轉申請`)
    await Promise.all([loadPlan(), loadPending(), load(), loadCounts()])
  } finally {
    migrating.value = false
  }
}

// ---------- 一般使用者：申請 ----------
const mine = ref([])
const requesting = ref(null)

async function loadMine () {
  mine.value = (await http.get('/category-requests')).data
}

function onSent () {
  requesting.value = null
  loadMine()
}

async function withdraw (r) {
  if (!window.confirm(`撤回「${r.name}」的申請？`)) return
  await http.delete(`/category-requests/${r.id}`)
  toast('已撤回')
  await loadMine()
}

onMounted(() => {
  load()
  loadCounts().catch(() => {})
  if (auth.isAdmin) {
    loadPending()
    loadPlan()
  } else {
    loadMine()
  }
})
</script>

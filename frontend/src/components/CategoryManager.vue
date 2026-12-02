<template>
  <div class="card" style="max-width: 560px">
    <div class="card-body">
      <form class="d-flex gap-2 mb-3" @submit.prevent="add">
        <input v-model="newName" class="form-control" placeholder="新分類名稱" aria-label="新分類名稱" maxlength="30" required>
        <button type="submit" class="btn btn-primary text-nowrap">新增</button>
      </form>
      <ul class="list-group list-group-flush">
        <li v-for="c in categories" :key="c.id" class="list-group-item bg-transparent d-flex align-items-center gap-2 px-0">
          <template v-if="editing === c.id">
            <input v-model="editName" class="form-control form-control-sm" aria-label="分類名稱" maxlength="30" @keyup.enter="rename(c)">
            <button type="button" class="btn btn-sm btn-primary text-nowrap" @click="rename(c)">儲存</button>
            <button type="button" class="btn btn-sm btn-outline-primary text-nowrap" @click="editing = null">取消</button>
          </template>
          <template v-else>
            <span class="me-auto">{{ c.name }}</span>
            <span v-if="counts[c.name]" class="small text-secondary text-nowrap" :title="`完讀率 ${counts[c.name].rate.toFixed(1)}%`">{{ counts[c.name].read }} / {{ counts[c.name].total }} 已讀</span>
            <span v-else-if="countsLoaded" class="small text-secondary text-nowrap">0 本</span>
            <button type="button" class="btn btn-sm btn-outline-primary text-nowrap" @click="startEdit(c)">改名</button>
            <button type="button" class="btn btn-sm btn-outline-danger text-nowrap" @click="remove(c)">刪除</button>
          </template>
        </li>
        <li v-if="loaded && !categories.length" class="list-group-item bg-transparent text-secondary px-0">還沒有分類</li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '../api/http'
import { toast } from './AppToast.vue'
import { categoryCompletion } from '../utils/stats'

// 分類管理（規劃書 4.6）
const categories = ref([])
const loaded = ref(false)
const newName = ref('')
const editing = ref(null)
const editName = ref('')

async function load () {
  categories.value = (await http.get('/categories')).data
  loaded.value = true
}

// 每個分類的已讀 / 總本數（2026-12-02 新增），完讀率詳見閱讀統計 → 完讀分析 → 分類完讀率
const books = ref([])
const countsLoaded = ref(false)
const counts = computed(() => Object.fromEntries(categoryCompletion(books.value).map(r => [r.name, r])))

async function loadCounts () {
  const params = { shelf: 'mine', page: 1, size: 5000 }
  books.value = (await http.get('/books', { params, silent: true })).data.items
  countsLoaded.value = true
}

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
  if (!window.confirm(`確定刪除「${c.name}」？這個分類的書會變成未分類。`)) return
  await http.delete(`/categories/${c.id}`)
  toast('已刪除')
  await load()
}

onMounted(() => {
  load()
  loadCounts().catch(() => {})
})
</script>

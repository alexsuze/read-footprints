<template>
  <div ref="root" class="search-select">
    <input
      :id="id"
      ref="input"
      v-model="query"
      type="text"
      class="form-control pe-5"
      role="combobox"
      autocomplete="off"
      :aria-expanded="open"
      :aria-controls="`${id}-list`"
      :aria-activedescendant="open && active >= 0 ? `${id}-opt-${active}` : undefined"
      :placeholder="selectedLabel"
      @focus="openList"
      @click="openList"
      @input="onInput"
      @keydown.down.prevent="move(1)"
      @keydown.up.prevent="move(-1)"
      @keydown.enter="onEnter"
      @keydown.esc.stop="close"
      @keydown.tab="close"
    >
    <i class="bi bi-chevron-down toggle" aria-hidden="true"></i>
    <ul v-if="open" :id="`${id}-list`" class="list-group shadow-sm options" role="listbox">
      <li
        v-for="(o, i) in filtered"
        :id="`${id}-opt-${i}`"
        :key="o.value"
        class="list-group-item list-group-item-action"
        :class="{ active: i === active, chosen: o.value === modelValue }"
        role="option"
        :aria-selected="o.value === modelValue"
        @mousedown.prevent="choose(o)"
        @mouseenter="active = i"
      >{{ o.label }}<i v-if="o.value === modelValue" class="bi bi-check2 float-end"></i></li>
      <li v-if="!filtered.length && !canCreate" class="list-group-item text-secondary small">找不到「{{ query.trim() }}」</li>
      <li v-if="canCreate" class="list-group-item list-group-item-action small create" role="option" :aria-selected="false" @mousedown.prevent="create">
        <i class="bi bi-plus-lg me-1"></i>{{ createLabel }}「{{ query.trim() }}」
      </li>
    </ul>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

// 可搜尋的下拉選單（2026-12-09，先用在書籍表單的分類）：打字篩選，上下鍵移動、Enter 選、Esc 關閉
// options：[{ value, label }]；沒選中時輸入框顯示目前選項的名稱
const props = defineProps({
  id: { type: String, required: true },
  modelValue: { type: [String, Number], default: '' },
  options: { type: Array, required: true },
  // 有值時，打的字沒有完全相同的選項，清單最下面會出現「{createLabel}「打的字」」，點了發出 create（2026-12-10 分類申請）
  createLabel: { type: String, default: '' }
})
const emit = defineEmits(['update:modelValue', 'create'])

const root = ref(null)
const input = ref(null)
const open = ref(false)
const query = ref('')
const active = ref(-1)

const selectedLabel = computed(() => props.options.find(o => o.value === props.modelValue)?.label ?? '')
const filtered = computed(() => {
  const q = query.value.trim().toLowerCase()
  // 輸入框顯示的就是目前選項時，視同還沒打字，列出全部
  if (!q || query.value === selectedLabel.value) return props.options
  return props.options.filter(o => o.label.toLowerCase().includes(q))
})

const canCreate = computed(() => {
  const q = query.value.trim()
  if (!props.createLabel || !q || query.value === selectedLabel.value) return false
  return !props.options.some(o => o.label.toLowerCase() === q.toLowerCase())
})

function create () {
  const q = query.value.trim()
  close()
  emit('create', q)
}

// 不在打字時，輸入框顯示目前選的名稱
function showSelected () {
  query.value = selectedLabel.value
}
watch(() => [props.modelValue, props.options], showSelected, { immediate: true })

function openList () {
  if (open.value) return
  open.value = true
  active.value = filtered.value.findIndex(o => o.value === props.modelValue)
  input.value?.select()
}

function onInput () {
  open.value = true
  active.value = filtered.value.length ? 0 : -1
}

function move (delta) {
  if (!open.value) return openList()
  const n = filtered.value.length
  if (n) active.value = (active.value + delta + n) % n
}

function onEnter (e) {
  if (!open.value) return // 讓表單正常送出
  e.preventDefault()
  const o = filtered.value[active.value]
  if (o) choose(o)
}

function choose (o) {
  emit('update:modelValue', o.value)
  query.value = o.label
  open.value = false
}

function close () {
  open.value = false
  showSelected()
}

// 點到元件外面就關閉並還原顯示
function onDocClick (e) {
  if (open.value && !root.value?.contains(e.target)) close()
}
onMounted(() => document.addEventListener('mousedown', onDocClick))
onBeforeUnmount(() => document.removeEventListener('mousedown', onDocClick))
</script>

<style scoped>
.search-select { position: relative; }
.toggle { position: absolute; right: 12px; top: 50%; transform: translateY(-50%); pointer-events: none; color: var(--rf-ink-2); font-size: 12px; }
.options { position: absolute; z-index: 20; left: 0; right: 0; top: calc(100% + 2px); max-height: 240px; overflow-y: auto; }
.options .list-group-item { cursor: pointer; padding: 6px 12px; background: #FFFDF8; border-color: var(--rf-line); color: var(--rf-ink); }
.options .list-group-item.active { background: var(--rf-paper-2); color: var(--rf-ink); border-color: var(--rf-line); }
.options .list-group-item.create { color: var(--rf-wood); }
.options .list-group-item.chosen { color: var(--rf-wood); font-weight: 500; }
</style>

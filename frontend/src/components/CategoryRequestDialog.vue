<template>
  <Teleport to="body">
    <div class="modal-backdrop show req-backdrop"></div>
    <div class="modal d-block req-modal" tabindex="-1" role="dialog" aria-modal="true" aria-label="申請新分類" @keydown.esc.stop="$emit('close')">
      <div class="modal-dialog">
        <form class="modal-content" @submit.prevent="send">
          <div class="modal-header">
            <h2 class="modal-title h5">申請新分類</h2>
            <button type="button" class="btn-close" aria-label="關閉" @click="$emit('close')"></button>
          </div>
          <div class="modal-body">
            <p class="small text-secondary">分類是大家共用的，送出後由管理員審核，核准後就能選用。</p>
            <label class="form-label" for="cr-name">分類名稱（必填）</label>
            <input id="cr-name" ref="nameInput" v-model="name" class="form-control mb-3" maxlength="30" required>
            <label class="form-label" for="cr-note">說明（選填）</label>
            <textarea id="cr-note" v-model="note" class="form-control" rows="2" maxlength="200" placeholder="例如：想把旅遊書另外分一類"></textarea>
          </div>
          <div class="modal-footer">
            <button type="button" class="btn btn-outline-primary" @click="$emit('close')">取消</button>
            <button type="submit" class="btn btn-primary" :disabled="sending">送出申請</button>
          </div>
        </form>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '../api/http'
import { toast } from './AppToast.vue'

// 分類申請（2026-12-10）：一般使用者從設定 → 分類管理，或書籍表單的分類下拉「找不到？申請新分類」開啟
const props = defineProps({ initialName: { type: String, default: '' } })
const emit = defineEmits(['close', 'sent'])

const name = ref(props.initialName.trim())
const note = ref('')
const sending = ref(false)
const nameInput = ref(null)

async function send () {
  sending.value = true
  try {
    const { data } = await http.post('/category-requests', { name: name.value, note: note.value })
    toast(`已送出「${data.name}」的分類申請，等管理員審核`)
    emit('sent', data)
  } finally {
    sending.value = false
  }
}

onMounted(() => nameInput.value?.focus())
</script>

<style scoped>
/* 可能疊在書籍表單上面 */
.req-backdrop { z-index: 1060; }
.req-modal { z-index: 1065; }
</style>

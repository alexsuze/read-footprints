<template>
  <div class="sub-tabs mb-3" role="group" aria-label="完讀分析項目">
    <button v-for="t in TABS" :key="t.value" type="button" class="btn btn-sm btn-outline-primary text-nowrap" :class="{ active: tab === t.value }" @click="tab = t.value">
      <i class="bi me-1" :class="t.icon"></i>{{ t.label }}
    </button>
  </div>

  <section v-if="tab === 'report'" class="card"><div class="card-body">
    <div class="d-flex align-items-center mb-2">
      <h2 class="h6 mb-0">{{ mode === 'year' ? '每年' : '每月' }}完讀<span class="text-secondary small fw-normal ms-2">共 {{ readBooks.length }} 本</span></h2>
      <div class="btn-group btn-group-sm ms-auto" role="group" aria-label="期間">
        <button type="button" class="btn btn-outline-primary" :class="{ active: mode === 'month' }" @click="mode = 'month'">月報</button>
        <button type="button" class="btn btn-outline-primary" :class="{ active: mode === 'year' }" @click="mode = 'year'">年報</button>
      </div>
    </div>
    <p v-if="!periods.length" class="text-secondary text-center py-5 mb-0">還沒有完讀紀錄</p>
    <EChart v-else :option="option" :height="340" :min-width="periods.length * (mode === 'month' ? 44 : 64)" />
  </div></section>

  <div v-else-if="tab === 'rate'" class="row g-3">
    <div class="col-lg-7">
      <section class="card h-100"><div class="card-body">
        <h2 class="h6 mb-2">各分類閱讀進度<span class="text-secondary small fw-normal ms-2">已讀 / 閱讀中 / 未讀</span></h2>
        <p v-if="!rates.length" class="text-secondary text-center py-5 mb-0">沒有資料</p>
        <EChart v-else :option="rateOption" :height="Math.max(200, rates.length * 34 + 60)" />
      </div></section>
    </div>
    <div class="col-lg-5">
      <section class="card h-100"><div class="card-body">
        <h2 class="h6 mb-2">分類完讀率<span class="text-secondary small fw-normal ms-2">低到高（0% 與 100% 排後面），共 {{ rates.length }} 類</span></h2>
        <div class="table-wrap">
          <table class="table table-sm mb-0">
            <thead><tr><th>分類</th><th class="text-end">已讀 / 總數</th><th class="text-end">閱讀中</th><th class="text-end">完讀率</th></tr></thead>
            <tbody>
              <tr v-for="r in rates" :key="r.name">
                <td>{{ r.name }}</td>
                <td class="text-end text-nowrap">{{ r.read }} / {{ r.total }}</td>
                <td class="text-end">{{ r.reading || '—' }}</td>
                <td class="text-end text-nowrap" :class="r.rate < 66.7 ? 'low' : 'ok'">{{ r.rate.toFixed(1) }}%</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p class="small text-secondary mt-2 mb-0">完讀率 = 已讀 ÷ 該分類總本數，閱讀中算未讀；低於 66.7% 標朱色。</p>
      </div></section>
    </div>
  </div>

  <RankingPanel v-else :books="readBooks" :type="tab" color="#7A8C5C" />
</template>

<script setup>
import { computed, ref } from 'vue'
import EChart from '../EChart.vue'
import RankingPanel from './RankingPanel.vue'
import { barOption } from '../../utils/chart'
import { categoryCompletion, completedByPeriod, RANKING_TYPES } from '../../utils/stats'

// 完讀分析（規劃書 4.5，照 1.0）：只算已讀的書；排行 + 月 / 年完讀本數
const props = defineProps({ books: { type: Array, required: true } })

const TABS = [...RANKING_TYPES, { value: 'report', label: '月 / 年報', icon: 'bi-calendar3' }, { value: 'rate', label: '分類完讀率', icon: 'bi-pie-chart' }]
const tab = ref('category')
const mode = ref('month')

const readBooks = computed(() => props.books.filter(b => b.read))
const periods = computed(() => completedByPeriod(props.books, mode.value))
const option = computed(() => barOption({
  labels: periods.value.map(p => p.period),
  values: periods.value.map(p => p.value),
  color: '#7A8C5C',
  format: v => `${v} 本`,
  rotate: mode.value === 'month' ? 45 : 0
}))

// 分類完讀率（2026-12-02 新增）：每個分類一條橫條，依已讀 / 閱讀中 / 未讀疊色
const rates = computed(() => categoryCompletion(props.books))
const rateOption = computed(() => {
  const rows = [...rates.value].reverse() // ECharts 橫條由下往上畫，反過來讓順序跟表格一樣（第一個在最上面）
  const ink = '#6F6A60'
  const series = [
    { name: '已讀', key: 'read', color: '#7A8C5C' },
    { name: '閱讀中', key: 'reading', color: '#C9A227' },
    { name: '未讀', key: 'unread', color: '#E2DACA' }
  ].map(s => ({ name: s.name, type: 'bar', stack: 'all', barMaxWidth: 22, itemStyle: { color: s.color }, data: rows.map(r => r[s.key]) }))
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: ps => {
        const r = rows[ps[0].dataIndex]
        return `${r.name}：完讀 ${r.rate.toFixed(1)}%<br>已讀 ${r.read} · 閱讀中 ${r.reading} · 未讀 ${r.unread}（共 ${r.total} 本）`
      }
    },
    legend: { top: 0, right: 0, textStyle: { color: ink }, itemWidth: 12, itemHeight: 10 },
    grid: { left: 8, right: 16, top: 30, bottom: 8, containLabel: true },
    xAxis: { type: 'value', minInterval: 1, axisLabel: { color: ink }, splitLine: { lineStyle: { color: '#E2DACA' } } },
    yAxis: { type: 'category', data: rows.map(r => r.name), axisLabel: { color: ink }, axisTick: { show: false } },
    series
  }
})
</script>

<style scoped>
.table-wrap { max-height: 420px; overflow-y: auto; }
.table-wrap thead th { position: sticky; top: 0; background: var(--rf-card); }
.low { color: var(--rf-vermilion); }
.ok { color: #5F6F43; }
</style>

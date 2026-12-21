<template>
  <div class="dashboard">
    <header class="dash-header">
      <div>
        <h2>情绪洞察看板</h2>
        <p>回顾近期情绪波动与高频诱因，更温柔地了解自己</p>
      </div>
      <div class="dash-controls">
        <el-radio-group v-model="days" @change="loadStats">
          <el-radio-button :value="7">近 7 天</el-radio-button>
          <el-radio-button :value="14">近 14 天</el-radio-button>
          <el-radio-button :value="30">近 30 天</el-radio-button>
        </el-radio-group>
        <el-button :loading="loading" circle icon="Refresh" @click="loadStats" />
      </div>
    </header>

    <div v-loading="loading" class="dash-body">
      <!-- 概览指标卡 -->
      <div class="kpi-grid">
        <div class="kpi-card">
          <span class="kpi-label">周期内倾诉次数</span>
          <strong class="kpi-value">{{ stats?.totalRecords ?? 0 }}</strong>
          <span class="kpi-sub">近 {{ days }} 天有效情绪记录</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">平均情绪积极度</span>
          <strong class="kpi-value warm">
            {{ stats?.averageScore != null ? `${stats.averageScore} / 10` : '--' }}
          </strong>
          <span class="kpi-sub">1 极度消极 · 5 平静 · 10 极度积极</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">最常出现的情绪</span>
          <strong class="kpi-value lavender">{{ stats?.dominantEmotion || '暂无记录' }}</strong>
          <span class="kpi-sub">基于周期内主情绪频次统计</span>
        </div>
      </div>

      <!-- 图表区 -->
      <div class="chart-grid">
        <div class="panel-card">
          <h3>主情绪分布</h3>
          <div v-if="!stats?.distribution?.length" class="chart-empty">
            近 {{ days }} 天还没有情绪记录，快去聊几句吧～
          </div>
          <div v-show="stats?.distribution?.length" ref="pieRef" class="chart-canvas"></div>
        </div>

        <div class="panel-card">
          <h3>每日情绪积极度趋势</h3>
          <div ref="lineRef" class="chart-canvas"></div>
        </div>
      </div>

      <!-- 诱因榜 + 情绪日记 -->
      <div class="bottom-grid">
        <div class="panel-card">
          <h3>高频情绪诱因 Top 5</h3>
          <div v-if="!stats?.topTriggers?.length" class="list-empty">暂无明显情绪诱因记录</div>
          <div v-else class="trigger-list">
            <div v-for="(item, idx) in stats.topTriggers" :key="item.trigger" class="trigger-row">
              <span class="rank">{{ idx + 1 }}</span>
              <span class="trigger-name">{{ item.trigger }}</span>
              <el-tag size="small" effect="light">{{ item.count }} 次</el-tag>
            </div>
          </div>
        </div>

        <div class="panel-card">
          <h3>近期情绪日记</h3>
          <div v-if="!stats?.recentRecords?.length" class="list-empty">暂无情绪记录</div>
          <div v-else class="diary-list">
            <div v-for="rec in stats.recentRecords" :key="rec.messageId" class="diary-item">
              <div class="diary-top">
                <el-tag size="small" effect="plain" type="warning">
                  {{ rec.primaryEmotion || '平静' }} · {{ rec.emotionScore ?? '-' }}分
                </el-tag>
                <span class="diary-time">{{ rec.createdAt }}</span>
              </div>
              <div class="diary-text">{{ rec.contentSnippet }}</div>
              <div v-if="rec.triggers?.length" class="diary-triggers">
                诱因：{{ rec.triggers.join('、') }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { getEmotionStatsApi } from '@/api/emotion'

const days = ref(7)
const loading = ref(false)
const stats = ref(null)

const pieRef = ref(null)
const lineRef = ref(null)
let pieChart = null
let lineChart = null

onMounted(() => {
  loadStats()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  pieChart?.dispose()
  lineChart?.dispose()
})

function handleResize() {
  pieChart?.resize()
  lineChart?.resize()
}

async function loadStats() {
  loading.value = true
  try {
    stats.value = await getEmotionStatsApi(days.value)
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

function renderCharts() {
  if (!stats.value) return

  // 1. 情绪分布环形图
  if (pieRef.value && stats.value.distribution?.length) {
    if (!pieChart) {
      pieChart = echarts.init(pieRef.value)
    }
    pieChart.setOption({
      tooltip: {
        trigger: 'item',
        formatter: '{b}：{c} 次 ({d}%)'
      },
      legend: {
        bottom: 0,
        textStyle: { color: '#7a6b61' }
      },
      color: ['#e87a5d', '#8b7fd4', '#58b38c', '#f0b45c', '#e08aa8', '#6da9d2'],
      series: [
        {
          type: 'pie',
          radius: ['44%', '70%'],
          center: ['50%', '44%'],
          itemStyle: {
            borderRadius: 8,
            borderColor: '#fffdf9',
            borderWidth: 2
          },
          label: { show: false },
          data: stats.value.distribution.map((d) => ({
            name: d.emotion,
            value: d.count
          }))
        }
      ]
    })
    pieChart.resize()
  }

  // 2. 每日情绪折线图
  if (lineRef.value) {
    if (!lineChart) {
      lineChart = echarts.init(lineRef.value)
    }
    const trend = stats.value.dailyTrend || []
    lineChart.setOption({
      tooltip: {
        trigger: 'axis',
        formatter: (params) => {
          const item = params[0]
          const raw = trend[item.dataIndex]
          if (!raw || raw.avgScore == null) {
            return `${item.axisValue}<br/>当日暂无聊天记录`
          }
          return `${item.axisValue}<br/>平均积极度：<b>${raw.avgScore} / 10</b><br/>发言次数：${raw.count} 条`
        }
      },
      grid: { left: 36, right: 20, top: 24, bottom: 32 },
      xAxis: {
        type: 'category',
        data: trend.map((t) => t.date.slice(5)),
        axisLine: { lineStyle: { color: '#dfd3c5' } },
        axisLabel: { color: '#7a6b61' }
      },
      yAxis: {
        type: 'value',
        min: 1,
        max: 10,
        splitLine: { lineStyle: { color: '#f1e7db', type: 'dashed' } },
        axisLabel: { color: '#7a6b61' }
      },
      series: [
        {
          name: '平均情绪分',
          type: 'line',
          smooth: true,
          connectNulls: true,
          symbolSize: 8,
          itemStyle: { color: '#e87a5d' },
          lineStyle: { width: 3, color: '#e87a5d' },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(232, 122, 93, 0.28)' },
              { offset: 1, color: 'rgba(232, 122, 93, 0.02)' }
            ])
          },
          data: trend.map((t) => t.avgScore)
        }
      ]
    })
    lineChart.resize()
  }
}
</script>

<style scoped>
.dashboard {
  height: 100%;
  overflow-y: auto;
  padding: 24px 32px 36px;
  background: var(--bg-page);
}

.dash-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 22px;
}

.dash-header h2 {
  margin: 0;
  font-size: 22px;
  color: var(--text-primary);
}

.dash-header p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.dash-controls {
  display: flex;
  align-items: center;
  gap: 10px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 18px;
}

.kpi-card,
.panel-card {
  background: var(--bg-card);
  border: 1px solid var(--border-soft);
  border-radius: 18px;
  padding: 20px;
  box-shadow: 0 4px 18px rgba(92, 65, 45, 0.04);
}

.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.kpi-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.kpi-value {
  font-size: 28px;
  font-weight: 700;
  color: var(--text-primary);
}

.kpi-value.warm {
  color: var(--accent-warm);
}

.kpi-value.lavender {
  color: var(--accent-lavender);
}

.kpi-sub {
  font-size: 12px;
  color: var(--text-muted);
}

.chart-grid {
  display: grid;
  grid-template-columns: 1fr 1.45fr;
  gap: 16px;
  margin-bottom: 18px;
}

.panel-card h3 {
  margin: 0 0 14px;
  font-size: 15px;
  color: var(--text-primary);
}

.chart-canvas {
  width: 100%;
  height: 270px;
}

.chart-empty,
.list-empty {
  height: 180px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-muted);
  font-size: 13px;
}

.bottom-grid {
  display: grid;
  grid-template-columns: 1fr 1.45fr;
  gap: 16px;
}

.trigger-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.trigger-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 12px;
  background: #faf5ee;
}

.rank {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--accent-soft);
  color: var(--accent-warm);
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.trigger-name {
  flex: 1;
  font-size: 14px;
  color: var(--text-primary);
}

.diary-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 300px;
  overflow-y: auto;
}

.diary-item {
  padding: 12px 14px;
  border-radius: 12px;
  background: #faf5ee;
}

.diary-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.diary-time {
  font-size: 12px;
  color: var(--text-muted);
}

.diary-text {
  font-size: 13px;
  color: var(--text-primary);
  line-height: 1.5;
}

.diary-triggers {
  margin-top: 4px;
  font-size: 12px;
  color: var(--text-secondary);
}
</style>

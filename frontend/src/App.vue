<template>
  <div v-if="!session.token" class="login-page">
    <section class="login-panel">
      <div>
        <h1>银行交易流水安全分析与风控平台</h1>
        <p>安全 SQL 查询、可配置规则识别、风险事件处置与审计留痕。</p>
      </div>
      <el-form :model="loginForm" label-position="top" @submit.prevent>
        <el-form-item label="账号">
          <el-input v-model="loginForm.username" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="loginForm.password" type="password" autocomplete="current-password" show-password />
        </el-form-item>
        <el-button type="primary" :icon="Key" :loading="loading.login" @click="doLogin">登录</el-button>
      </el-form>
      <div class="demo-users">
        <span>演示账号</span>
        <button @click="fillUser('admin', 'admin123')">管理员</button>
        <button @click="fillUser('analyst', 'analyst123')">数据分析员</button>
        <button @click="fillUser('risk', 'risk123')">风控专员</button>
        <button @click="fillUser('auditor', 'auditor123')">审计员</button>
      </div>
    </section>
  </div>

  <el-container v-else class="app-shell">
    <el-aside width="236px">
      <div class="brand">
        <el-icon><DataAnalysis /></el-icon>
        <span>风控平台</span>
      </div>
      <el-menu :default-active="activeView" @select="activeView = $event">
        <el-menu-item index="dashboard"><el-icon><TrendCharts /></el-icon><span>风险总览</span></el-menu-item>
        <el-menu-item index="sql"><el-icon><Search /></el-icon><span>安全 SQL 查询</span></el-menu-item>
        <el-menu-item index="rules"><el-icon><SetUp /></el-icon><span>风控规则</span></el-menu-item>
        <el-menu-item index="events"><el-icon><Warning /></el-icon><span>风险事件</span></el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header>
        <div>
          <strong>{{ titleMap[activeView] }}</strong>
          <span>{{ subtitleMap[activeView] }}</span>
        </div>
        <div class="userbar">
          <el-tag effect="plain">{{ roleLabel(session.roleCode) }}</el-tag>
          <span>{{ session.displayName }}</span>
          <el-button :icon="SwitchButton" text @click="logout">退出</el-button>
        </div>
      </el-header>
      <el-main>
        <section v-show="activeView === 'dashboard'" class="view">
          <div class="metric-grid">
            <div class="metric"><span>交易笔数</span><strong>{{ summary.transactionCount ?? '-' }}</strong></div>
            <div class="metric"><span>风险事件</span><strong>{{ summary.riskEventCount ?? '-' }}</strong></div>
            <div class="metric"><span>待处理</span><strong>{{ summary.pendingRiskCount ?? '-' }}</strong></div>
            <div class="metric"><span>SQL 查询</span><strong>{{ summary.sqlQueryCount ?? '-' }}</strong></div>
          </div>
          <div class="chart-grid">
            <div ref="dailyChart" class="chart"></div>
            <div ref="riskChart" class="chart"></div>
            <div ref="ruleChart" class="chart"></div>
            <div ref="accountChart" class="chart"></div>
          </div>
        </section>

        <section v-show="activeView === 'sql'" class="view">
          <div class="toolbar">
            <el-button :icon="DocumentChecked" @click="sqlForm.sql = sampleSql.safe">交易样例</el-button>
            <el-button :icon="Lock" @click="sqlForm.sql = sampleSql.mask">脱敏样例</el-button>
            <el-button :icon="CircleClose" @click="sqlForm.sql = sampleSql.blocked">拦截样例</el-button>
            <el-button type="primary" :icon="Search" :loading="loading.sql" @click="runSql">执行查询</el-button>
          </div>
          <el-input
            v-model="sqlForm.sql"
            class="sql-editor"
            type="textarea"
            :autosize="{ minRows: 7, maxRows: 10 }"
            spellcheck="false"
          />
          <div class="query-result">
            <div class="result-meta">
              <span>返回 {{ sqlResult.returnedRows ?? 0 }} 行</span>
              <span>耗时 {{ sqlResult.elapsedMs ?? 0 }} ms</span>
              <el-tag v-if="sqlResult.masked" type="warning" effect="plain">已脱敏</el-tag>
            </div>
            <el-table :data="sqlResult.rows || []" height="360" border>
              <el-table-column v-for="col in sqlResult.columns || []" :key="col" :prop="col" :label="columnLabel(col)" min-width="150" show-overflow-tooltip>
                <template #default="{ row }">
                  {{ cellText(row[col]) }}
                </template>
              </el-table-column>
            </el-table>
          </div>
        </section>

        <section v-show="activeView === 'rules'" class="view">
          <div class="toolbar">
            <el-button type="primary" :icon="Refresh" :loading="loading.scan" @click="doScan">扫描交易流水</el-button>
            <el-button :icon="RefreshRight" @click="loadRules">刷新规则</el-button>
          </div>
          <el-table :data="rules" border height="620">
            <el-table-column label="规则编码" width="160">
              <template #default="{ row }">{{ ruleLabel(row.ruleCode) }}</template>
            </el-table-column>
            <el-table-column prop="ruleName" label="规则名称" width="160" />
            <el-table-column label="类型" width="130">
              <template #default="{ row }">{{ ruleTypeLabel(row.ruleType) }}</template>
            </el-table-column>
            <el-table-column label="等级" width="100">
              <template #default="{ row }">{{ riskLevelLabel(row.riskLevel) }}</template>
            </el-table-column>
            <el-table-column prop="riskScore" label="分值" width="90" />
            <el-table-column label="阈值" width="180">
              <template #default="{ row }">
                {{ ruleThreshold(row) }}
              </template>
            </el-table-column>
            <el-table-column prop="description" label="触发逻辑" min-width="340" show-overflow-tooltip />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.enabled ? 'success' : 'info'" effect="plain">{{ row.enabled ? '启用' : '停用' }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </section>

        <section v-show="activeView === 'events'" class="view">
          <div class="toolbar">
            <el-select v-model="eventStatus" clearable placeholder="全部状态" style="width: 180px" @change="loadEvents">
              <el-option label="待处理" value="PENDING" />
              <el-option label="已确认" value="CONFIRMED" />
              <el-option label="误报" value="FALSE_POSITIVE" />
              <el-option label="已关闭" value="CLOSED" />
            </el-select>
            <el-button :icon="RefreshRight" @click="loadEvents">刷新事件</el-button>
          </div>
          <el-table :data="events" border height="620">
            <el-table-column prop="eventNo" label="事件编号" width="130" />
            <el-table-column prop="transactionNo" label="交易编号" width="130" />
            <el-table-column label="命中规则" width="150">
              <template #default="{ row }">{{ ruleLabel(row.ruleCode) }}</template>
            </el-table-column>
            <el-table-column label="等级" width="90">
              <template #default="{ row }">{{ riskLevelLabel(row.riskLevel) }}</template>
            </el-table-column>
            <el-table-column prop="riskScore" label="分值" width="80" />
            <el-table-column prop="eventReason" label="触发原因" min-width="280" show-overflow-tooltip />
            <el-table-column label="状态" width="130">
              <template #default="{ row }">{{ statusLabel(row.handleStatus) }}</template>
            </el-table-column>
            <el-table-column label="处置" width="230" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="success" @click="updateEvent(row, 'CONFIRMED')">确认</el-button>
                <el-button size="small" @click="updateEvent(row, 'FALSE_POSITIVE')">误报</el-button>
                <el-button size="small" @click="updateEvent(row, 'CLOSED')">关闭</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { nextTick, onMounted, reactive, ref, watch } from 'vue'
import * as echarts from 'echarts'
import {
  CircleClose,
  DocumentChecked,
  Key,
  Lock,
  Refresh,
  RefreshRight,
  Search,
  SwitchButton
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  apiError,
  executeSql,
  getCharts,
  getEvents,
  getRules,
  getSummary,
  handleEvent,
  login,
  scanRules
} from './api'

const activeView = ref('dashboard')
const titleMap = {
  dashboard: '风险总览',
  sql: '安全 SQL 查询',
  rules: '风控规则',
  events: '风险事件'
}
const subtitleMap = {
  dashboard: '交易流水、风险事件和规则命中概览',
  sql: '只读查询、字段脱敏、越权拦截和查询审计',
  rules: '可配置阈值与规则解释',
  events: '识别、确认、误报、关闭的处置闭环'
}

const session = reactive({
  token: localStorage.getItem('bankRiskToken'),
  username: localStorage.getItem('bankRiskUsername'),
  displayName: localStorage.getItem('bankRiskDisplayName'),
  roleCode: localStorage.getItem('bankRiskRole')
})
const loginForm = reactive({ username: 'admin', password: 'admin123' })
const loading = reactive({ login: false, sql: false, scan: false })
const summary = reactive({})
const rules = ref([])
const events = ref([])
const eventStatus = ref('PENDING')
const sqlForm = reactive({
  sql: 'SELECT transaction_no, payer_account_no, payee_account_no, transaction_amount, transaction_time, trans_channel FROM transaction_flow ORDER BY transaction_time DESC'
})
const sqlResult = reactive({ columns: [], rows: [], returnedRows: 0, elapsedMs: 0, masked: false })
const sampleSql = {
  safe: 'SELECT transaction_no, transaction_amount, transaction_time, trans_channel, trans_status FROM transaction_flow ORDER BY transaction_time DESC',
  mask: 'SELECT customer_no, customer_name, id_no, mobile FROM customer_info',
  blocked: 'SELECT * FROM transaction_flow; DROP TABLE transaction_flow'
}

const roleMap = {
  ADMIN: '系统管理员',
  ANALYST: '数据分析员',
  RISK: '风控专员',
  AUDITOR: '审计员'
}

const riskLevelMap = {
  LOW: '低风险',
  MEDIUM: '中风险',
  HIGH: '高风险'
}

const statusMap = {
  PENDING: '待处理',
  CONFIRMED: '已确认',
  FALSE_POSITIVE: '误报',
  CLOSED: '已关闭',
  SUCCESS: '成功',
  FAILED: '失败',
  REVERSED: '冲正'
}

const ruleMap = {
  LARGE_AMOUNT: '单笔大额交易',
  HIGH_FREQUENCY: '短时高频转账',
  NIGHT_TRANSFER: '夜间异常交易',
  NEW_ACCOUNT_LARGE: '新户大额转账',
  BLACKLIST_HIT: '黑名单账户命中'
}

const ruleTypeMap = {
  AMOUNT: '金额阈值',
  FREQUENCY: '频率阈值',
  TIME_WINDOW: '时间窗口',
  ACCOUNT_AGE: '账户年龄',
  BLACKLIST: '名单命中'
}

const channelMap = {
  MOBILE_BANK: '手机银行',
  ONLINE_BANK: '网上银行',
  ATM: '自助设备',
  BRANCH: '柜面'
}

const customerTypeMap = {
  PERSON: '个人',
  CORP: '企业'
}

const columnMap = {
  id: '编号',
  customer_no: '客户编号',
  customer_name: '客户名称',
  customer_type: '客户类型',
  risk_level: '客户风险等级',
  id_type: '证件类型',
  id_no: '证件号码',
  mobile: '手机号',
  open_date: '开户日期',
  created_at: '创建时间',
  transaction_no: '交易编号',
  payer_account_no: '付款账户',
  payee_account_no: '收款账户',
  counterparty_account: '对手方账户',
  transaction_amount: '交易金额',
  transaction_type: '交易类型',
  transaction_time: '交易时间',
  trans_channel: '交易渠道',
  trans_status: '交易状态',
  location: '交易地点',
  device_id: '设备编号',
  ip_address: 'IP 地址',
  remark: '备注'
}

const dailyChart = ref(null)
const riskChart = ref(null)
const ruleChart = ref(null)
const accountChart = ref(null)
let chartInstances = []

function fillUser(username, password) {
  loginForm.username = username
  loginForm.password = password
}

async function doLogin() {
  loading.login = true
  try {
    const data = await login(loginForm)
    Object.assign(session, data)
    localStorage.setItem('bankRiskToken', data.token)
    localStorage.setItem('bankRiskUsername', data.username)
    localStorage.setItem('bankRiskDisplayName', data.displayName)
    localStorage.setItem('bankRiskRole', data.roleCode)
    ElMessage.success('登录成功')
    await loadAll()
  } catch (error) {
    ElMessage.error(apiError(error))
  } finally {
    loading.login = false
  }
}

function logout() {
  localStorage.removeItem('bankRiskToken')
  localStorage.removeItem('bankRiskUsername')
  localStorage.removeItem('bankRiskDisplayName')
  localStorage.removeItem('bankRiskRole')
  Object.assign(session, { token: '', username: '', displayName: '', roleCode: '' })
}

async function loadAll() {
  await Promise.all([loadDashboard(), loadRules(), loadEvents()])
}

async function loadDashboard() {
  try {
    Object.assign(summary, await getSummary())
    const charts = await getCharts()
    await nextTick()
    renderCharts(charts)
  } catch (error) {
    ElMessage.error(apiError(error))
  }
}

async function loadRules() {
  try {
    rules.value = await getRules()
  } catch (error) {
    ElMessage.error(apiError(error))
  }
}

async function loadEvents() {
  try {
    events.value = await getEvents(eventStatus.value)
  } catch (error) {
    ElMessage.error(apiError(error))
  }
}

async function runSql() {
  loading.sql = true
  try {
    const data = await executeSql({ sql: sqlForm.sql, page: 1, size: 100 })
    Object.assign(sqlResult, data)
    ElMessage.success('查询完成')
  } catch (error) {
    ElMessage.error(apiError(error))
  } finally {
    loading.sql = false
  }
}

async function doScan() {
  loading.scan = true
  try {
    const data = await scanRules()
    ElMessage.success(`扫描完成，新增 ${data.createdEvents} 个风险事件`)
    await Promise.all([loadDashboard(), loadEvents()])
  } catch (error) {
    ElMessage.error(apiError(error))
  } finally {
    loading.scan = false
  }
}

async function updateEvent(row, handleStatus) {
  try {
    await handleEvent(row.id, { handleStatus, handleComment: `前端演示处置为${statusLabel(handleStatus)}` })
    ElMessage.success('处置状态已更新')
    await Promise.all([loadDashboard(), loadEvents()])
  } catch (error) {
    ElMessage.error(apiError(error))
  }
}

function ruleThreshold(row) {
  const parts = []
  if (row.thresholdAmount) parts.push(`金额>=${row.thresholdAmount}`)
  if (row.thresholdCount) parts.push(`次数>=${row.thresholdCount}`)
  if (row.windowMinutes) parts.push(`${row.windowMinutes}分钟`)
  if (row.startHour !== null && row.startHour !== undefined) parts.push(`${row.startHour}:00-${row.endHour}:00`)
  return parts.join(' / ') || '硬性命中'
}

function roleLabel(value) {
  return roleMap[value] || value || '-'
}

function riskLevelLabel(value) {
  return riskLevelMap[value] || value || '-'
}

function statusLabel(value) {
  return statusMap[value] || value || '-'
}

function ruleLabel(value) {
  return ruleMap[value] || value || '-'
}

function ruleTypeLabel(value) {
  return ruleTypeMap[value] || value || '-'
}

function columnLabel(value) {
  return columnMap[value] || value
}

function cellText(value) {
  if (value === null || value === undefined) return ''
  if (riskLevelMap[value]) return riskLevelMap[value]
  if (statusMap[value]) return statusMap[value]
  if (channelMap[value]) return channelMap[value]
  if (customerTypeMap[value]) return customerTypeMap[value]
  if (value === 'TRANSFER') return '转账'
  if (value === 'ID_CARD') return '身份证'
  return value
}

function renderCharts(charts) {
  chartInstances.forEach((chart) => chart.dispose())
  chartInstances = [dailyChart, riskChart, ruleChart, accountChart].map((target) => echarts.init(target.value))
  const daily = charts.dailyAmount || []
  chartInstances[0].setOption({
    title: { text: '每日交易金额', left: 12, top: 8, textStyle: { fontSize: 14 } },
    tooltip: {},
    grid: { left: 54, right: 24, top: 54, bottom: 38 },
    xAxis: { type: 'category', data: daily.map((item) => String(item.DAY || item.day).slice(0, 10)) },
    yAxis: { type: 'value' },
    series: [{ type: 'line', smooth: true, data: daily.map((item) => Number(item.AMOUNT || item.amount || 0)), itemStyle: { color: '#2563eb' }, areaStyle: { opacity: 0.08 } }]
  })
  const levels = charts.riskLevel || []
  chartInstances[1].setOption({
    title: { text: '风险等级分布', left: 12, top: 8, textStyle: { fontSize: 14 } },
    tooltip: { trigger: 'item' },
    series: [{ type: 'pie', radius: ['42%', '68%'], center: ['50%', '55%'], data: levels.map((item) => ({ name: riskLevelLabel(item.RISK_LEVEL || item.risk_level), value: item.COUNT || item.count })) }]
  })
  const hits = charts.ruleHits || []
  chartInstances[2].setOption({
    title: { text: '规则命中统计', left: 12, top: 8, textStyle: { fontSize: 14 } },
    tooltip: {},
    grid: { left: 54, right: 24, top: 54, bottom: 62 },
    xAxis: { type: 'category', data: hits.map((item) => ruleLabel(item.RULE_CODE || item.rule_code)), axisLabel: { rotate: 20 } },
    yAxis: { type: 'value' },
    series: [{ type: 'bar', data: hits.map((item) => item.COUNT || item.count), itemStyle: { color: '#0f766e' } }]
  })
  const accounts = charts.highRiskAccounts || []
  chartInstances[3].setOption({
    title: { text: '高风险账户排行', left: 12, top: 8, textStyle: { fontSize: 14 } },
    tooltip: {},
    grid: { left: 118, right: 24, top: 54, bottom: 38 },
    xAxis: { type: 'value' },
    yAxis: { type: 'category', data: accounts.map((item) => item.ACCOUNT_NO || item.account_no) },
    series: [{ type: 'bar', data: accounts.map((item) => item.COUNT || item.count), itemStyle: { color: '#b45309' } }]
  })
}

watch(activeView, async (view) => {
  if (view === 'dashboard') await loadDashboard()
})

window.addEventListener('resize', () => {
  chartInstances.forEach((chart) => chart.resize())
})

onMounted(async () => {
  if (session.token) {
    await loadAll()
  }
})
</script>

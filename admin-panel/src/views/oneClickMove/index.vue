<template>
  <div class="move-queue-container">
    <el-card class="move-queue-card">
      <template #header>
        <div class="card-header">
          <span>{{ typeMeta[currentMoveType].label }}{{ currentMoveType === '1' ? '执行管理' : '队列管理' }}</span>
          <el-button :loading="refreshButtonLoading" @click="handleRefresh">刷新</el-button>
        </div>
      </template>

      <el-tabs v-model="currentMoveType" class="outer-type-tabs" @tab-change="handleOprTypeChange">
        <el-tab-pane label="一键搬家" name="2" />
        <el-tab-pane label="单次搬家" name="0" />
        <el-tab-pane label="自动转图搬家" name="1" />
      </el-tabs>

      <div class="overview-grid">
        <div class="overview-item">
          <div class="overview-label">进行中的{{ typeMeta[currentMoveType].label }}数量</div>
          <div class="overview-value">{{ typeOverview.runningCount }}</div>
        </div>
        <div class="overview-item">
          <div class="overview-label">进行中用户数</div>
          <div class="overview-value">{{ typeOverview.runningUserCount }}</div>
        </div>
        <div class="overview-item">
          <div class="overview-label">{{ currentMoveType === '1' ? '排队及执行任务数' : '进行中任务数' }}</div>
          <div class="overview-value">{{ typeOverview.queueSize }}</div>
        </div>
        <div class="overview-item">
          <div class="overview-label">{{ typeMeta[currentMoveType].label }}排队人数</div>
          <div class="overview-value">{{ typeOverview.waitingUserCount }}</div>
        </div>
      </div>

      <el-divider>队列配置</el-divider>

      <el-form
        ref="formRef"
        :model="form"
        label-width="180px"
        class="move-queue-form"
      >
        <el-form-item label="最大并行任务数">
          <el-input
            v-model="form.maxParallelTasks"
            placeholder="请输入最大并行任务数"
            style="width: 320px"
          />
        </el-form-item>

        <el-form-item label="每批处理商品数量">
          <el-input
            v-model="form.batchSize"
            placeholder="请输入每批处理商品数量"
            style="width: 320px"
          />
        </el-form-item>

        <el-form-item label="批次间休眠时长(ms)">
          <el-input
            v-model="form.batchSleepMs"
            placeholder="请输入批次间休眠时长"
            style="width: 320px"
          />
        </el-form-item>

        <el-form-item v-if="currentMoveType === '1'" label="定时扫描间隔">
          <div class="auto-scan-fields">
            <el-select v-model="scanForm.delayMs" :disabled="!scanConfigLoaded || saving" style="width: 200px" placeholder="请选择扫描间隔">
              <el-option v-for="option in scanIntervals" :key="option.value" :label="option.label" :value="option.value" />
              <el-option v-if="!scanIntervals.some(option => option.value === scanForm.delayMs)" :label="`当前：每 ${scanForm.delayMs / 60000} 分钟`" :value="scanForm.delayMs" />
            </el-select>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
        </el-form-item>
      </el-form>

      <el-tabs v-model="activeTab" class="task-tabs">
        <el-tab-pane :label="currentMoveType === '1' ? '当前执行任务' : '搬家任务列表'" name="current">
          <el-form :inline="true" :model="searchForm" class="search-form">
            <el-form-item label="用户ID">
              <el-input
                v-model.trim="searchForm.userId"
                clearable
                placeholder="请输入用户ID"
                style="width: 180px"
              />
            </el-form-item>
            <el-form-item label="昵称/用户名">
              <el-input
                v-model.trim="searchForm.displayName"
                clearable
                placeholder="请输入昵称/用户名"
                style="width: 180px"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="handleSearch">搜索</el-button>
            </el-form-item>
            <el-form-item>
              <el-button @click="handleResetSearch">重置</el-button>
            </el-form-item>
          </el-form>

          <el-table
            v-loading="currentLoading"
            :data="filteredTaskList"
            border
            stripe
            class="task-table"
          >
            <el-table-column prop="taskId" :label="currentMoveType === '1' ? '执行ID' : '任务ID'" min-width="180" show-overflow-tooltip />
            <el-table-column v-if="currentMoveType === '1'" prop="registrationTaskId" label="登记任务ID" min-width="180" show-overflow-tooltip />
            <el-table-column prop="userId" label="用户ID" min-width="100" />
            <el-table-column label="昵称/用户名" min-width="120" show-overflow-tooltip>
              <template #default="{ row }">
                {{ getRowDisplayName(row) || '-' }}
              </template>
            </el-table-column>
            <el-table-column prop="oprDate" label="操作日期" min-width="110" />
            <el-table-column label="操作类型" min-width="110">
              <template #default="{ row }">
                {{ formatOprType(row.oprType) }}
              </template>
            </el-table-column>
            <el-table-column prop="taskUrl" label="任务链接" min-width="220" show-overflow-tooltip />

            <el-table-column :label="currentMoveType === '1' ? '执行状态' : '数据库状态'" :fixed="currentMoveType === '1' ? 'right' : false" min-width="120">
              <template #default="{ row }">
                <el-tag size="small" :type="getTaskStatusTag(row.taskStatus)">
                  {{ formatTaskStatus(row.taskStatus, row.oprType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="currentMoveType !== '1'" label="队列状态" min-width="120">
              <template #default="{ row }">
                <el-tag size="small" :type="getQueueStatusTag(row.queueStatus)">
                  {{ formatQueueStatus(row.queueStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="排队位置" min-width="100">
              <template #default="{ row }">
                {{ row.queuePosition ?? '-' }}
              </template>
            </el-table-column>
            <el-table-column label="预计等待(秒)" min-width="120">
              <template #default="{ row }">
                {{ row.estimatedWaitSeconds ?? 0 }}
              </template>
            </el-table-column>
            <el-table-column prop="taskTotal" :label="currentMoveType === '1' ? '已扫描商品数' : '一共数量'" min-width="120" />
            <el-table-column :label="currentMoveType === '1' ? '已保存商品数' : '已搬数量'" min-width="120">
              <template #default="{ row }">
                {{ row.finishedCount ?? 0 }}
              </template>
            </el-table-column>
            <el-table-column label="开始时间" min-width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.startTime) }}
              </template>
            </el-table-column>
            <el-table-column label="结束时间" min-width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.endTime) }}
              </template>
            </el-table-column>
            <el-table-column label="创建时间" min-width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="currentMoveType === '1' ? '执行历史' : '历史任务列表'" name="history">
          <el-form :inline="true" :model="historySearchForm" class="search-form">
            <el-form-item label="用户ID">
              <el-input
                v-model.trim="historySearchForm.userId"
                clearable
                placeholder="请输入用户ID"
                style="width: 180px"
              />
            </el-form-item>
            <el-form-item label="用户名">
              <el-input
                v-model.trim="historySearchForm.userName"
                clearable
                placeholder="请输入用户名"
                style="width: 180px"
              />
            </el-form-item>

            <el-form-item :label="currentMoveType === '1' ? '执行状态' : '任务状态'">
              <el-select
                v-model="historySearchForm.taskStatus"
                clearable
                :placeholder="currentMoveType === '1' ? '请选择执行状态' : '请选择任务状态'"
                style="width: 180px"
              >
                <el-option :label="currentMoveType === '1' ? '扫描处理完成' : '已完成'" value="2" />
                <el-option label="失败" value="3" />
                <el-option label="已取消" value="4" />
                <el-option v-if="currentMoveType === '1'" label="异常中断" value="5" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="handleHistorySearch">搜索</el-button>
            </el-form-item>
            <el-form-item>
              <el-button @click="handleHistoryResetSearch">重置</el-button>
            </el-form-item>
          </el-form>

          <el-table
            v-loading="historyLoading"
            :data="historyTaskList"
            border
            stripe
            class="task-table"
          >
            <el-table-column prop="taskId" :label="currentMoveType === '1' ? '执行ID' : '任务ID'" min-width="180" show-overflow-tooltip />
            <el-table-column v-if="currentMoveType === '1'" prop="registrationTaskId" label="登记任务ID" min-width="180" show-overflow-tooltip />
            <el-table-column prop="userId" label="用户ID" min-width="100" />
            <el-table-column prop="userName" label="用户名" min-width="120" show-overflow-tooltip />
            <el-table-column prop="oprDate" label="操作日期" min-width="110" />
            <el-table-column label="操作类型" min-width="110">
              <template #default="{ row }">
                {{ formatOprType(row.oprType) }}
              </template>
            </el-table-column>
            <el-table-column prop="taskUrl" label="任务链接" min-width="220" show-overflow-tooltip />

            <el-table-column :label="currentMoveType === '1' ? '执行状态' : '任务状态'" :fixed="currentMoveType === '1' ? 'right' : false" min-width="120">
              <template #default="{ row }">
                <el-tag size="small" :type="getTaskStatusTag(row.taskStatus)">
                  {{ formatTaskStatus(row.taskStatus, row.oprType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="currentMoveType !== '1'" label="队列状态" min-width="120">
              <template #default="{ row }">
                <el-tag size="small" :type="getQueueStatusTag(row.queueStatus)">
                  {{ formatQueueStatus(row.queueStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="currentMoveType !== '1'" label="排队位置" min-width="100">
              <template #default="{ row }">
                {{ row.queuePosition ?? '-' }}
              </template>
            </el-table-column>
            <el-table-column v-if="currentMoveType !== '1'" label="预计等待(秒)" min-width="120">
              <template #default="{ row }">
                {{ row.estimatedWaitSeconds ?? 0 }}
              </template>
            </el-table-column>
            <el-table-column prop="taskTotal" :label="currentMoveType === '1' ? '已扫描商品数' : '一共数量'" min-width="120" />
            <el-table-column :label="currentMoveType === '1' ? '已保存商品数' : '已搬数量'" min-width="120">
              <template #default="{ row }">
                {{ row.finishedCount ?? 0 }}
              </template>
            </el-table-column>
            <el-table-column v-if="currentMoveType === '1'" prop="newCount" label="新增商品" min-width="100" />
            <el-table-column v-if="currentMoveType === '1'" prop="updatedCount" label="属性同步投递" min-width="120" />
            <el-table-column v-if="currentMoveType === '1'" prop="offShelfCount" label="自动下架" min-width="100" />
            <el-table-column v-if="currentMoveType === '1'" prop="failureReason" label="失败/中断原因" min-width="220" show-overflow-tooltip />
            <el-table-column label="开始时间" min-width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.startTime) }}
              </template>
            </el-table-column>
            <el-table-column label="结束时间" min-width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.endTime) }}
              </template>
            </el-table-column>
            <el-table-column label="创建时间" min-width="170">
              <template #default="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              background
              layout="total, sizes, prev, pager, next, jumper"
              :current-page="historyPagination.page"
              :page-size="historyPagination.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              :total="historyPagination.total"
              @current-change="handleHistoryPageChange"
              @size-change="handleHistorySizeChange"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script>
import { getMoveBatchQueueConfig, getMoveBatchTaskHistory, updateMoveBatchQueueConfig, getAutoMoveScanConfig, updateAutoMoveScanConfig } from '@/api/index.js'
import { AUTO_MOVE_SCAN_INTERVALS } from '@/utils/autoMoveScan.js'
import { ElMessage } from 'element-plus'

const SILENT_REFRESH_INTERVAL_MS = 10000

const TYPE_META = {
  '2': { label: '一键搬家' },
  '0': { label: '单次搬家' },
  '1': { label: '自动转图搬家' }
}

function createOverview() {
  return {
    queueSize: 0,
    runningCount: 0,
    runningUserCount: 0,
    waitingCount: 0,
    waitingUserCount: 0
  }
}

function createEmptyHistoryPagination() {
  return {
    page: 1,
    pageSize: 10,
    total: 0
  }
}

export default {
  name: 'OneClickMove',
  computed: {
    filteredTaskList() {
      const oprType = String(this.currentMoveType)
      const userIdKeyword = String(this.appliedSearchForm.userId || '').trim()
      const displayNameKeyword = String(this.appliedSearchForm.displayName || '').trim().toLowerCase()

      return this.taskList.filter((row) => {
        if (String(row.oprType) !== oprType) return false
        const matchesUserId = !userIdKeyword || String(row.userId ?? '').includes(userIdKeyword)
        const displayName = String(this.getRowDisplayName(row) || '').toLowerCase()
        const matchesDisplayName = !displayNameKeyword || displayName.includes(displayNameKeyword)
        return matchesUserId && matchesDisplayName
      })
    },
    typeOverview() {
      const oprType = String(this.currentMoveType)
      if (!Array.isArray(this.taskList) || this.taskList.length === 0) {
        return createOverview()
      }

      const typed = this.taskList.filter((t) => String(t.oprType) === oprType)

      if (typed.length === 0) {
        return createOverview()
      }

      const isRuntimeStatus = (task, status, legacyStatus) => {
        const runtimeStatus = String(task.queueStatus ?? '').trim()
        return runtimeStatus ? runtimeStatus === status : String(task.taskStatus) === legacyStatus
      }
      const runningCount = typed.filter((t) => isRuntimeStatus(t, 'running', '1')).length
      const waitingCount = typed.filter((t) => isRuntimeStatus(t, 'waiting', '0')).length
      const runningUserSet = new Set()
      const waitingUserSet = new Set()
      typed.forEach((t) => {
        const uid = String(t.userId ?? '')
        if (isRuntimeStatus(t, 'running', '1')) runningUserSet.add(uid)
        if (isRuntimeStatus(t, 'waiting', '0')) waitingUserSet.add(uid)
      })

      return {
        queueSize: runningCount + waitingCount,
        runningCount,
        runningUserCount: runningUserSet.size,
        waitingCount,
        waitingUserCount: waitingUserSet.size
      }
    },
    refreshButtonLoading() {
      return this.activeTab === 'history' ? this.historyLoading : this.currentLoading
    },
    typeMeta() {
      return TYPE_META
    }
  },
  data() {
    return {
      currentMoveType: '2',
      activeTab: 'current',
      scanIntervals: AUTO_MOVE_SCAN_INTERVALS,
      scanForm: { delayMs: 600000 },
      scanConfigLoaded: false,
      scanRequestVersion: 0,
      form: {
        maxParallelTasks: '',
        batchSize: '',
        batchSleepMs: ''
      },
      searchForm: {
        userId: '',
        displayName: ''
      },
      appliedSearchForm: {
        userId: '',
        displayName: ''
      },
      historySearchForm: {
        userId: '',
        userName: '',
        taskStatus: ''
      },
      appliedHistorySearchForm: {
        userId: '',
        userName: '',
        taskStatus: ''
      },
      overview: createOverview(),
      taskList: [],
      historyTaskList: [],
      historyPagination: createEmptyHistoryPagination(),
      currentLoading: false,
      historyLoading: false,
      historyRequestVersion: 0,
      saving: false,
      pollingTimer: null,
      silentRefreshing: false,
      historyLoadedMap: { '2': false, '0': false, '1': false }
    }
  },
  created() {
    this.loadCurrentData({ showLoading: true, refreshForm: true })
    this.startSilentRefresh()
  },
  beforeUnmount() {
    this.stopSilentRefresh()
  },
  watch: {
    activeTab(newVal) {
      if (newVal === 'history') {
        this.ensureHistoryLoaded()
      }
    }
  },
  methods: {
    handleOprTypeChange(val) {
      this.scanRequestVersion++
      this.scanConfigLoaded = false
      this.currentMoveType = String(val)
      this.resetHistoryState()
      this.loadCurrentData({ showLoading: true, refreshForm: true })
      if (this.activeTab === 'history') {
        this.ensureHistoryLoaded()
      }
    },

    async handleRefresh() {
      if (this.activeTab === 'history') {
        await this.loadHistoryData({
          showLoading: true,
          page: this.historyPagination.page,
          pageSize: this.historyPagination.pageSize
        })
        return
      }
      await this.loadCurrentData({ showLoading: true, refreshForm: true })
    },

    async loadCurrentData(options = {}) {
      const { showLoading = false, refreshForm = true, silent = false } = options

      if (showLoading) this.currentLoading = true
      if (silent) this.silentRefreshing = true

      try {
        const requestedMode = this.currentMoveType
        const res = await getMoveBatchQueueConfig({ oprType: requestedMode })
        if (requestedMode !== this.currentMoveType) return
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          const data = payload.data || {}
          if (refreshForm) {
            this.form.maxParallelTasks = this.toInputValue(data.maxParallelTasks)
            this.form.batchSize = this.toInputValue(data.batchSize)
            this.form.batchSleepMs = this.toInputValue(data.batchSleepMs)
          }
          this.applyRuntimeData(data)
          if (refreshForm && requestedMode === '1') await this.loadScanConfig()
          return
        }
        this.resetRuntimeData()
        if (!silent) ElMessage.error(payload?.message || '加载配置失败')
      } catch (error) {
        this.resetRuntimeData()
        if (!silent) console.error('load move queue config failed:', error)
      } finally {
        if (showLoading) this.currentLoading = false
        if (silent) this.silentRefreshing = false
      }
    },

    async loadHistoryData(options = {}) {
      const {
        showLoading = false,
        page = this.historyPagination.page,
        pageSize = this.historyPagination.pageSize
      } = options

      const requestVersion = ++this.historyRequestVersion
      if (showLoading) this.historyLoading = true

      try {
        const params = this.buildHistoryQuery(page, pageSize)
        const res = await getMoveBatchTaskHistory(params)
        if (requestVersion !== this.historyRequestVersion) return
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          const data = payload.data || {}
          this.historyTaskList = Array.isArray(data.records) ? data.records : (Array.isArray(data.items) ? data.items : [])
          this.historyPagination.page = Number(data.current) || Number(data.page) || page
          this.historyPagination.pageSize = Number(data.size) || pageSize
          this.historyPagination.total = Number(data.total) || 0
          this.historyLoadedMap[this.currentMoveType] = true
          return
        }
        if (showLoading) ElMessage.error(payload?.message || '加载历史任务失败')
      } catch (error) {
        if (requestVersion !== this.historyRequestVersion) return
        if (showLoading) console.error('load move task history failed:', error)
      } finally {
        if (showLoading) this.historyLoading = false
      }
    },

    ensureHistoryLoaded() {
      if (this.historyLoadedMap[this.currentMoveType]) return
      this.loadHistoryData({ showLoading: true })
    },

    resetHistoryState() {
      this.historyRequestVersion++
      this.historyTaskList = []
      this.historyPagination = createEmptyHistoryPagination()
      this.historySearchForm = { userId: '', userName: '', taskStatus: '' }
      this.appliedHistorySearchForm = { userId: '', userName: '', taskStatus: '' }
    },

    async loadScanConfig() {
      const version = ++this.scanRequestVersion
      this.scanConfigLoaded = false
      try {
        const res = await getAutoMoveScanConfig()
        if (version !== this.scanRequestVersion || this.currentMoveType !== '1') return
        const payload = res?.data
        if (payload?.success !== true || payload?.code !== 200) throw new Error(payload?.message || '加载扫描配置失败')
        const data = payload.data || {}
        this.scanForm.delayMs = Number(data.delayMs ?? 600000)
        this.scanConfigLoaded = true
      } catch (error) {
        if (version === this.scanRequestVersion && this.currentMoveType === '1') ElMessage.error(error.message || '加载扫描配置失败')
      }
    },

    async handleSave() {
      const params = this.buildUpdateParams()
      let scanParams = null
      if (params.oprType === '1') {
        if (!this.scanConfigLoaded) {
          ElMessage.error('请先成功加载扫描配置后再保存')
          return
        }
        const delayMs = Number(this.scanForm.delayMs)
        if (!Number.isInteger(delayMs) || delayMs < 60000 || delayMs > 2147483647) {
          ElMessage.error('扫描间隔至少1分钟')
          return
        }
        scanParams = { enabled: true, delayMs }
      }
      this.saving = true
      try {
        const res = await updateMoveBatchQueueConfig(params)
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          if (scanParams) {
            const scanRes = await updateAutoMoveScanConfig(scanParams)
            const scanPayload = scanRes?.data
            if (scanPayload?.success !== true || scanPayload?.code !== 200) {
              ElMessage.error(scanPayload?.message || '队列配置已保存，扫描配置保存失败')
              return
            }
          }
          ElMessage.success(payload.message || '保存成功')
          await this.loadCurrentData({ showLoading: true, refreshForm: true })
          return
        }
        ElMessage.error(payload?.message || '保存失败')
      } catch (error) {
        ElMessage.error(scanParams ? '保存未完成，请刷新核对队列及扫描配置' : '保存配置失败')
        console.error('save move queue config failed:', error)
      } finally {
        this.saving = false
      }
    },

    handleSearch() {
      this.appliedSearchForm = {
        userId: this.searchForm.userId,
        displayName: this.searchForm.displayName
      }
    },

    handleResetSearch() {
      this.searchForm.userId = ''
      this.searchForm.displayName = ''
      this.appliedSearchForm = { userId: '', displayName: '' }
    },

    handleHistorySearch() {
      this.appliedHistorySearchForm = {
        userId: this.historySearchForm.userId,
        userName: this.historySearchForm.userName,
        taskStatus: this.historySearchForm.taskStatus
      }
      this.historyPagination.page = 1
      this.loadHistoryData({ showLoading: true, page: 1, pageSize: this.historyPagination.pageSize })
    },

    handleHistoryResetSearch() {
      this.historySearchForm.userId = ''
      this.historySearchForm.userName = ''
      this.historySearchForm.taskStatus = ''
      this.appliedHistorySearchForm = { userId: '', userName: '', taskStatus: '' }
      this.historyPagination.page = 1
      this.loadHistoryData({ showLoading: true, page: 1, pageSize: this.historyPagination.pageSize })
    },

    handleHistoryPageChange(page) {
      this.historyPagination.page = page
      this.loadHistoryData({ showLoading: true, page, pageSize: this.historyPagination.pageSize })
    },

    handleHistorySizeChange(pageSize) {
      this.historyPagination.pageSize = pageSize
      this.historyPagination.page = 1
      this.loadHistoryData({ showLoading: true, page: 1, pageSize })
    },

    startSilentRefresh() {
      this.stopSilentRefresh()
      this.pollingTimer = window.setInterval(() => {
        if (this.currentLoading || this.saving || this.silentRefreshing) return
        this.loadCurrentData({ silent: true, refreshForm: false })
      }, SILENT_REFRESH_INTERVAL_MS)
    },

    stopSilentRefresh() {
      if (this.pollingTimer) {
        window.clearInterval(this.pollingTimer)
        this.pollingTimer = null
      }
    },

    applyRuntimeData(data) {
      this.overview = {
        queueSize: data.queueSize ?? 0,
        runningCount: data.runningCount ?? 0,
        runningUserCount: data.runningUserCount ?? 0,
        waitingCount: data.waitingCount ?? 0,
        waitingUserCount: data.waitingUserCount ?? 0
      }
      this.taskList = Array.isArray(data.taskList) ? data.taskList : []
    },

    resetRuntimeData() {
      this.overview = createOverview()
      this.taskList = []
    },

    buildUpdateParams() {
      const params = { oprType: this.currentMoveType }
      const fields = ['maxParallelTasks', 'batchSize', 'batchSleepMs']
      fields.forEach((field) => {
        const value = this.normalizeNumber(this.form[field])
        if (value !== undefined) params[field] = value
      })
      return params
    },

    buildHistoryQuery(page, pageSize) {
      const params = {
        page,
        pageSize,
        oprType: this.currentMoveType
      }
      const userId = String(this.appliedHistorySearchForm.userId || '').trim()
      const userName = String(this.appliedHistorySearchForm.userName || '').trim()
      const taskStatus = String(this.appliedHistorySearchForm.taskStatus || '').trim()
      if (userId) params.userId = userId
      if (userName) params.userName = userName
      if (taskStatus) params.taskStatus = taskStatus
      return params
    },

    normalizeNumber(value) {
      if (value === '' || value === null || value === undefined) return undefined
      const trimmed = String(value).trim()
      if (!trimmed) return undefined
      const parsed = Number(trimmed)
      return Number.isNaN(parsed) ? undefined : parsed
    },

    toInputValue(value) {
      return value === null || value === undefined ? '' : String(value)
    },

    getRowDisplayName(row) {
      if (!row || typeof row !== 'object') return ''
      return row.nickname || row.userName || row.userNickname || row.nickName || ''
    },

    formatOprType(value) {
      const mapping = {
        '0': '单次搬家',
        '1': '自动转图搬家',
        '2': '一键搬家'
      }
      return mapping[String(value)] || String(value ?? '-')
    },

    formatTaskStatus(value, oprType) {
      if (String(oprType) === '1' && String(value) === '2') return '扫描处理完成'
      const mapping = {
        '0': '排队中',
        '1': '执行中',
        '2': '已完成',
        '3': '失败',
        '4': '已取消',
        '5': '异常中断',
        finished: '已完成',
        failed: '失败',
        canceled: '已取消',
        cancelled: '已取消'
      }
      return mapping[String(value)] || String(value ?? '-')
    },

    getTaskStatusTag(value) {
      const mapping = {
        '0': 'info',
        '1': 'warning',
        '2': 'success',
        '3': 'danger',
        '4': 'info',
        '5': 'danger',
        finished: 'success',
        failed: 'danger',
        canceled: 'info',
        cancelled: 'info'
      }
      return mapping[String(value)] || 'info'
    },

    formatQueueStatus(value) {
      const mapping = {
        idle: '等待下次执行',
        interrupted: '异常中断',
        waiting: '排队中',
        running: '执行中',
        completed: '已完成',
        finished: '已完成',
        failed: '失败',
        canceled: '已取消',
        cancelled: '已取消',
        unknown: '未知'
      }
      return mapping[String(value)] || value || '-'
    },

    getQueueStatusTag(value) {
      const mapping = {
        waiting: 'warning',
        running: 'success',
        completed: 'success',
        finished: 'success',
        failed: 'danger',
        canceled: 'info',
        cancelled: 'info',
        unknown: 'info'
      }
      return mapping[String(value)] || 'info'
    },

    formatDateTime(value) {
      if (!value) return '-'
      return String(value).replace('T', ' ')
    }
  }
}
</script>

<style lang="scss" scoped>
.move-queue-container {
  padding: 20px;

  .move-queue-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .outer-type-tabs {
      margin-bottom: 8px;

      :deep(.el-tabs__item) {
        font-size: 15px;
        font-weight: 500;
      }
    }

    .overview-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
      gap: 16px;
      margin-bottom: 8px;
    }

    .overview-item {
      padding: 18px;
      border: 1px solid #ebeef5;
      border-radius: 10px;
      background: linear-gradient(135deg, #f8fbff 0%, #f5f7fa 100%);
    }

    .overview-label {
      margin-bottom: 10px;
      font-size: 14px;
      color: #606266;
    }

    .overview-value {
      font-size: 30px;
      font-weight: 600;
      color: #303133;
      line-height: 1;
    }

    .move-queue-form {
      margin-bottom: 8px;
    }

    .auto-scan-fields {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 16px;

    }

    .task-tabs {
      margin-top: 4px;
    }

    .search-form {
      margin: 8px 0 16px;
    }

    .task-table {
      width: 100%;
    }

    .pagination-wrap {
      display: flex;
      justify-content: flex-end;
      margin-top: 16px;
    }
  }
}
</style>

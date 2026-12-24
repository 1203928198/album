<template>
  <div class="auto-scan-container">
    <el-card class="config-card">
      <template #header>
        <div class="card-header">
          <span>自动搬家扫描配置</span>
          <el-button :loading="configLoading" @click="loadConfig">刷新</el-button>
        </div>
      </template>

      <el-form ref="formRef" :model="form" label-width="180px">
        <el-form-item label="扫描总开关">
          <el-switch
            v-model="form.enabled"
            active-text="开启"
            inactive-text="关闭"
          />
          <div class="form-tip">关闭后定时器将跳过扫描，不再处理卡死的自动搬家任务</div>
        </el-form-item>

        <el-form-item label="扫描间隔">
          <el-select v-model="form.delayMs" placeholder="请选择扫描间隔" style="width: 220px">
            <el-option label="每 1 分钟" :value="60000" />
            <el-option label="每 5 分钟" :value="300000" />
            <el-option label="每 10 分钟（默认）" :value="600000" />
            <el-option label="每 30 分钟" :value="1800000" />
            <el-option label="每 1 小时" :value="3600000" />
            <el-option label="自定义" :value="-1" />
          </el-select>

          <el-input
            v-if="form.delayMs === -1"
            v-model.number="customDelayMin"
            type="number"
            min="1"
            placeholder="请输入分钟数"
            style="width: 180px; margin-left: 12px"
          >
            <template #append>分钟</template>
          </el-input>
          <div class="form-tip">两次扫描之间的间隔，自定义最少1分钟</div>
        </el-form-item>

        <el-form-item label="每批扫描数量">
          <el-input-number
            v-model="form.batchSize"
            :min="1"
            :max="500"
            style="width: 220px"
          />
          <div class="form-tip">每次扫描最多拉取多少条卡死任务</div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
          <el-button type="warning" :loading="triggering" @click="handleTrigger">立即手动触发一次扫描</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="stats-card">
      <template #header>
        <span>最近一次扫描执行统计</span>
      </template>
      <div class="stats-grid">
        <div class="stats-item">
          <div class="stats-label">最近扫描时间</div>
          <div class="stats-value">{{ formatDateTime(stats.lastScanTime) }}</div>
        </div>
        <div class="stats-item">
          <div class="stats-label">拉取任务数</div>
          <div class="stats-value">{{ stats.lastScannedCount ?? 0 }}</div>
        </div>
        <div class="stats-item">
          <div class="stats-label">成功重处理数</div>
          <div class="stats-value success">{{ stats.lastReprocessedCount ?? 0 }}</div>
        </div>
        <div class="stats-item">
          <div class="stats-label">失败数</div>
          <div class="stats-value fail">{{ stats.lastFailedCount ?? 0 }}</div>
        </div>
      </div>
    </el-card>

    <el-card class="stuck-card">
      <template #header>
        <div class="card-header">
          <span>当前卡死任务列表</span>
          <div>
            <el-select v-model="stuckLimit" style="width: 120px; margin-right: 10px">
              <el-option label="前 20 条" :value="20" />
              <el-option label="前 50 条" :value="50" />
              <el-option label="前 100 条" :value="100" />
            </el-select>
            <el-button :loading="stuckLoading" @click="loadStuckTasks">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table v-loading="stuckLoading" :data="stuckTasks" border stripe>
        <el-table-column prop="taskId" label="任务ID" min-width="200" show-overflow-tooltip />
        <el-table-column prop="userId" label="用户ID" min-width="100" />
        <el-table-column prop="userName" label="用户名" min-width="140" show-overflow-tooltip />
        <el-table-column label="任务状态" min-width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="getTaskStatusTag(row.taskStatus)">
              {{ formatTaskStatus(row.taskStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作类型" min-width="110">
          <template #default="{ row }">
            {{ row.oprType === '1' || row.oprType === 1 ? '自动搬家' : '手动搬家' }}
          </template>
        </el-table-column>
        <el-table-column prop="queueStatus" label="队列状态" min-width="110" />
        <el-table-column label="创建时间" min-width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="最后更新时间" min-width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.updateTime) }}
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script>
import {
  getAutoMoveScanConfig,
  updateAutoMoveScanConfig,
  triggerAutoMoveScan,
  getAutoMoveStuckTasks
} from '@/api/index.js'
import { ElMessage, ElMessageBox } from 'element-plus'

export default {
  name: 'AutoMoveScan',
  data() {
    return {
      configLoading: false,
      saving: false,
      triggering: false,
      form: {
        enabled: true,
        delayMs: 600000,
        batchSize: 10
      },
      customDelayMin: 10,
      stats: {
        lastScanTime: null,
        lastScannedCount: 0,
        lastReprocessedCount: 0,
        lastFailedCount: 0
      },
      stuckLoading: false,
      stuckTasks: [],
      stuckLimit: 50
    }
  },
  computed: {
    effectiveDelayMs() {
      if (this.form.delayMs !== -1) return this.form.delayMs
      return Math.round(Number(this.customDelayMin) * 60000)
    }
  },
  created() {
    this.loadConfig()
    this.loadStuckTasks()
  },
  methods: {
    async loadConfig() {
      this.configLoading = true
      try {
        const res = await getAutoMoveScanConfig()
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          const data = payload.data || {}
          const delayMs = data.delayMs ?? 600000
          let matched = false
          const presets = [60000, 300000, 600000, 1800000, 3600000]
          for (const p of presets) {
            if (p === delayMs) {
              this.form.delayMs = p
              matched = true
              break
            }
          }
          if (!matched) {
            this.form.delayMs = -1
            this.customDelayMin = delayMs / 60000
          }
          this.form.enabled = !!data.enabled
          this.form.batchSize = data.batchSize ?? 10
          this.stats = {
            lastScanTime: data.lastScanTime || null,
            lastScannedCount: data.lastScannedCount ?? 0,
            lastReprocessedCount: data.lastReprocessedCount ?? 0,
            lastFailedCount: data.lastFailedCount ?? 0
          }
          return
        }
        ElMessage.error(payload?.message || '加载扫描配置失败')
      } catch (error) {
        console.error('load auto scan config failed:', error)
      } finally {
        this.configLoading = false
      }
    },
    async handleSave() {
      const delayMs = this.effectiveDelayMs
      if (!Number.isFinite(delayMs) || delayMs < 60000 || delayMs > 2147483647) {
        ElMessage.error('请填写至少1分钟且未超出可保存范围的扫描间隔')
        return
      }
      this.saving = true
      try {
        const payload = {
          enabled: this.form.enabled,
          delayMs,
          batchSize: Number(this.form.batchSize) || 10
        }
        const res = await updateAutoMoveScanConfig(payload)
        const resp = res?.data
        if (resp?.success === true && resp?.code === 200) {
          ElMessage.success(resp.message || '保存成功')
          return
        }
        ElMessage.error(resp?.message || '保存失败')
      } catch (error) {
        console.error('save auto scan config failed:', error)
      } finally {
        this.saving = false
      }
    },
    async handleTrigger() {
      try {
        await ElMessageBox.confirm(
          '确认立即执行一次扫描？这会触发卡死任务的重处理',
          '手动触发扫描',
          { confirmButtonText: '立即执行', cancelButtonText: '取消', type: 'warning' }
        )
      } catch {
        return
      }

      this.triggering = true
      try {
        const res = await triggerAutoMoveScan()
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          const data = payload.data || {}
          ElMessage.success(
            `扫描完成：拉取 ${data.scannedCount ?? 0} 条，重处理 ${data.reprocessedCount ?? 0} 条，失败 ${data.failedCount ?? 0} 条`
          )
          await this.loadConfig()
          await this.loadStuckTasks()
          return
        }
        ElMessage.error(payload?.message || '触发失败')
      } catch (error) {
        console.error('trigger auto scan failed:', error)
      } finally {
        this.triggering = false
      }
    },
    async loadStuckTasks() {
      this.stuckLoading = true
      try {
        const res = await getAutoMoveStuckTasks({ limit: this.stuckLimit })
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          this.stuckTasks = Array.isArray(payload.data) ? payload.data : []
          return
        }
        ElMessage.error(payload?.message || '加载卡死任务失败')
      } catch (error) {
        console.error('load stuck tasks failed:', error)
      } finally {
        this.stuckLoading = false
      }
    },
    formatDateTime(value) {
      if (!value) return '-'
      return String(value).replace('T', ' ')
    },
    formatTaskStatus(value) {
      const mapping = {
        '0': '排队中',
        '1': '执行中',
        '2': '已完成',
        '3': '失败/异常'
      }
      return mapping[String(value)] || String(value ?? '-')
    },
    getTaskStatusTag(value) {
      const mapping = {
        '0': 'info',
        '1': 'warning',
        '2': 'success',
        '3': 'danger'
      }
      return mapping[String(value)] || 'info'
    }
  }
}
</script>

<style lang="scss" scoped>
.auto-scan-container {
  padding: 20px;

  .config-card,
  .stats-card,
  .stuck-card {
    margin-bottom: 20px;
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .form-tip {
    margin-top: 6px;
    font-size: 12px;
    color: #909399;
  }

  .stats-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
    gap: 16px;
  }

  .stats-item {
    padding: 18px;
    border: 1px solid #ebeef5;
    border-radius: 10px;
    background: linear-gradient(135deg, #f8fbff 0%, #f5f7fa 100%);
  }

  .stats-label {
    margin-bottom: 10px;
    font-size: 14px;
    color: #606266;
  }

  .stats-value {
    font-size: 28px;
    font-weight: 600;
    color: #303133;
    line-height: 1;

    &.success {
      color: #67c23a;
    }

    &.fail {
      color: #f56c6c;
    }
  }
}
</style>

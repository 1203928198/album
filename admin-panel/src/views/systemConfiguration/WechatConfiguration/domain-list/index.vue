<template>
  <div class="domain-list-container">
    <div class="page-header">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item>分站管理</el-breadcrumb-item>
        <el-breadcrumb-item>域名列表</el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <el-card class="domain-list-card" v-loading="loading">
      <el-table :data="domainList" border stripe class="domain-table">
        <el-table-column label="序号" width="80">
          <template #default="scope">
            {{ scope.$index + 1 }}
          </template>
        </el-table-column>
        <el-table-column label="根域名" prop="host" min-width="300" />
        <el-table-column label="操作" width="100" align="center">
          <template #default="scope">
            <el-button
              type="text"
              class="delete-btn"
              @click="handleDelete(scope.$index, scope.row.host)"
            >
              <el-icon><Delete /></el-icon>
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="domainList.length === 0" class="empty-state">
        <el-empty description="暂无域名" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue"
import { ElMessage, ElMessageBox } from "element-plus"
import { Delete } from "@element-plus/icons-vue"
import { getWxOpenConfig, updateWxOpenConfig } from "@/api/index"

const loading = ref(false)
const domainList = ref([])

// 加载域名列表
const loadDomainList = async () => {
  loading.value = true
  try {
    const res = await getWxOpenConfig()
    const body = res.data
    if (body && body.data) {
      const cfg = body.data.config || {}
      // 将字符串数组转换为对象数组，以便表格正确显示
      domainList.value = (cfg.allowedRedirectHosts || []).map(host => ({ host }))
    }
  } catch (e) {
    console.error("加载域名列表失败:", e)
    ElMessage.error("加载失败")
  } finally {
    loading.value = false
  }
}

// 删除域名
const handleDelete = async (index, host) => {
  try {
    await ElMessageBox.confirm(
      `确认删除域名 "${host}" 吗？`,
      "确认删除",
      {
        confirmButtonText: "确认删除",
        cancelButtonText: "取消",
        type: "warning"
      }
    )

    domainList.value.splice(index, 1)
    // 将对象数组转换回字符串数组保存
    await updateWxOpenConfig({
      allowedRedirectHosts: domainList.value.map(item => item.host)
    })
    ElMessage.success("删除成功")
  } catch (e) {
    if (e === "cancel" || e === "close") return
    console.error("删除域名失败:", e)
    ElMessage.error(e.message || "删除失败")
    // 回滚
    loadDomainList()
  }
}

onMounted(() => {
  loadDomainList()
})
</script>

<style lang="scss" scoped>
.domain-list-container {
  padding: 20px;

  .page-header {
    margin-bottom: 20px;
  }

  .domain-list-card {
    .domain-table {
      width: 100%;

      .delete-btn {
        color: #f56c6c;

        :deep(.el-icon) {
          margin-right: 4px;
        }
      }
    }

    .empty-state {
      padding: 40px;
    }
  }
}
</style>
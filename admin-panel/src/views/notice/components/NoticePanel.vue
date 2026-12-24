<template>
  <div class="notice-panel">
    <!-- 操作与筛选 -->
    <div class="panel-toolbar">
      <el-button type="primary" @click="handleAdd">添加{{ audienceLabel }}公告</el-button>
      <el-button @click="handleSearch">搜索</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <el-form :inline="true" :model="searchForm" class="search-form">
      <el-form-item label="关键词">
        <el-input
          v-model="searchForm.keyword"
          :placeholder="'公告标题/内容'"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
      </el-form-item>
      <el-form-item label="发布状态">
        <el-select v-model="searchForm.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="全部" value="" />
          <el-option label="已发布" :value="0" />
          <el-option label="未发布" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item label="置顶状态">
        <el-select v-model="searchForm.isTop" placeholder="请选择" clearable style="width: 120px">
          <el-option label="全部" value="" />
          <el-option label="已置顶" :value="1" />
          <el-option label="未置顶" :value="0" />
        </el-select>
      </el-form-item>
    </el-form>

    <el-table :data="noticeList" style="width: 100%" v-loading="loading">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="title" label="公告标题" min-width="200" show-overflow-tooltip />
      <el-table-column prop="content" label="公告内容" min-width="300" show-overflow-tooltip />
      <el-table-column prop="audience" label="公告对象" width="110" align="center">
        <template #default="scope">
          <el-tag :type="scope.row.audience === 2 ? 'warning' : 'success'" size="small">
            {{ scope.row.audience === 2 ? '卖家公告' : '买家公告' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="isTop" label="置顶状态" width="100" align="center">
        <template #default="scope">
          <el-tag :type="scope.row.isTop === 1 ? 'danger' : 'info'" size="small">
            {{ scope.row.isTop === 1 ? '已置顶' : '未置顶' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="发布状态" width="100" align="center">
        <template #default="scope">
          <el-tag :type="scope.row.status === 0 ? 'success' : 'warning'" size="small">
            {{ scope.row.status === 0 ? '已发布' : '未发布' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="publishTime" label="发布时间" width="170" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="scope">
          <el-button type="primary" link @click="handleView(scope.row)">查看</el-button>
          <el-button type="success" link @click="handleEdit(scope.row)">编辑</el-button>
          <el-button
            :type="scope.row.isTop === 1 ? 'warning' : 'info'"
            link
            @click="handleToggleTop(scope.row)"
          >
            {{ scope.row.isTop === 1 ? '取消置顶' : '置顶' }}
          </el-button>
          <el-button
            :type="scope.row.status === 0 ? 'warning' : 'success'"
            link
            @click="handleToggleStatus(scope.row)"
          >
            {{ scope.row.status === 0 ? '取消发布' : '发布' }}
          </el-button>
          <el-button type="danger" link @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty :description="`暂无${audienceLabel}`" :image-size="80" />
      </template>
    </el-table>

    <div class="pagination-container">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        @size-change="handleSizeChange"
        @current-change="handleCurrentChange"
      />
    </div>

    <!-- 查看公告详情对话框 -->
    <el-dialog v-model="viewDialogVisible" title="公告详情" width="700px">
      <div v-if="currentNotice" class="notice-detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="公告ID">{{ currentNotice.id }}</el-descriptions-item>
          <el-descriptions-item label="公告对象">
            <el-tag :type="currentNotice.audience === 2 ? 'warning' : 'success'">
              {{ currentNotice.audience === 2 ? '卖家公告' : '买家公告' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="公告标题" :span="2">{{ currentNotice.title }}</el-descriptions-item>
          <el-descriptions-item label="发布状态">
            <el-tag :type="currentNotice.status === 0 ? 'success' : 'warning'">
              {{ currentNotice.status === 0 ? '已发布' : '未发布' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="发布时间">{{ currentNotice.publishTime || '未发布' }}</el-descriptions-item>
          <el-descriptions-item label="创建时间" :span="2">{{ currentNotice.createTime }}</el-descriptions-item>
          <el-descriptions-item label="公告内容" :span="2">
            <div class="notice-content">{{ currentNotice.content }}</div>
          </el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="viewDialogVisible = false">关闭</el-button>
          <el-button type="primary" @click="handleEditFromView">编辑</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 添加/编辑公告对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="(isEdit ? '编辑' : '添加') + audienceLabel"
      width="700px"
    >
      <el-form
        ref="noticeFormRef"
        :model="noticeForm"
        :rules="noticeRules"
        label-width="120px"
      >
        <el-form-item label="公告对象">
          <el-radio-group v-model="noticeForm.audience" :disabled="isEdit ? false : false">
            <el-radio :label="1">买家公告</el-radio>
            <el-radio :label="2">卖家公告</el-radio>
          </el-radio-group>
          <div class="form-tip">选择该公告面向买家还是卖家展示</div>
        </el-form-item>
        <el-form-item label="公告标题" prop="title">
          <el-input
            v-model="noticeForm.title"
            placeholder="请输入公告标题，建议不超过50字"
            maxlength="100"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="公告内容" prop="content">
          <el-input
            v-model="noticeForm.content"
            type="textarea"
            :rows="8"
            placeholder="请输入公告内容，支持换行"
            maxlength="2000"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="是否置顶" prop="isTop">
          <el-radio-group v-model="noticeForm.isTop">
            <el-radio :label="1">置顶</el-radio>
            <el-radio :label="0">不置顶</el-radio>
          </el-radio-group>
          <div class="form-tip">置顶的公告会优先显示在列表顶部（每个公告对象各自独立置顶）</div>
        </el-form-item>
        <el-form-item label="发布状态" prop="status">
          <el-radio-group v-model="noticeForm.status">
            <el-radio :label="0">立即发布</el-radio>
            <el-radio :label="1">保存草稿</el-radio>
          </el-radio-group>
          <div class="form-tip">选择"立即发布"后用户端可见此公告</div>
        </el-form-item>
        <el-form-item label="发布时间" prop="publishTime" v-if="noticeForm.status === 0">
          <el-date-picker
            v-model="noticeForm.publishTime"
            type="datetime"
            placeholder="请选择发布时间（默认为当前时间）"
            format="YYYY-MM-DD HH:mm:ss"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
          <div class="form-tip">留空则使用当前时间</div>
        </el-form-item>
      </el-form>

      <template #footer>
        <span class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitNoticeForm" :loading="submitLoading">
            {{ isEdit ? '保存修改' : '确认添加' }}
          </el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from "vue";
import {
  getAdminArticleList,
  addAdminArticle,
  updateAdminArticle,
  deleteAdminArticle,
} from "@/api";
import { ElMessage, ElMessageBox } from "element-plus";

const props = defineProps({
  // 1=买家公告 2=卖家公告
  audience: { type: Number, required: true },
  // 父级 Tab 切换 / 其它列表变更时的刷新信号
  refreshTick: { type: Number, default: 0 },
});
const emit = defineEmits(["changed"]);

const audienceLabel = computed(() => (props.audience === 2 ? "卖家公告" : "买家公告"));

// 查询表单
const searchForm = reactive({
  keyword: "",
  status: "",
  isTop: "",
});

const dialogVisible = ref(false);
const viewDialogVisible = ref(false);
const isEdit = ref(false);
const submitLoading = ref(false);
const noticeFormRef = ref();
const currentNotice = ref(null);

const noticeForm = reactive({
  id: undefined,
  title: "",
  content: "",
  audience: props.audience,
  isTop: 0,
  status: 0,
  publishTime: "",
});

const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);
const noticeList = ref([]);

const noticeRules = {
  title: [
    { required: true, message: "请输入公告标题", trigger: "blur" },
    { min: 2, max: 100, message: "标题长度在2-100个字符之间", trigger: "blur" },
  ],
  content: [
    { required: true, message: "请输入公告内容", trigger: "blur" },
    { min: 5, max: 2000, message: "内容长度在5-2000个字符之间", trigger: "blur" },
  ],
};

const fetchNoticeList = async () => {
  try {
    loading.value = true;
    const res = await getAdminArticleList({
      page: currentPage.value,
      pageSize: pageSize.value,
      title: searchForm.keyword || undefined,
      status: searchForm.status === "" ? undefined : searchForm.status,
      isTop: searchForm.isTop === "" ? undefined : searchForm.isTop,
      audience: props.audience,
    });

    if (res.data?.code === 200) {
      noticeList.value = res.data.data.items || res.data.data.content || [];
      total.value = res.data.data.total || res.data.data.totalElements || 0;
    } else if (res.code === 200) {
      noticeList.value = res.data.items || res.data.content || res.data || [];
      total.value = res.data.total || res.data.totalElements || noticeList.value.length;
    }
  } catch (error) {
    console.error("获取公告列表失败:", error);
    ElMessage.error("获取公告列表失败：" + (error.message || "未知错误"));
    noticeList.value = [];
  } finally {
    loading.value = false;
  }
};

// 父级切换 Tab / 刷新信号变化时刷新
watch(
  () => [props.audience, props.refreshTick],
  () => {
    currentPage.value = 1;
    fetchNoticeList();
  },
  { immediate: true }
);

const handleView = (row) => {
  currentNotice.value = row;
  viewDialogVisible.value = true;
};

const handleEditFromView = () => {
  viewDialogVisible.value = false;
  handleEdit(currentNotice.value);
};

const handleAdd = () => {
  isEdit.value = false;
  Object.assign(noticeForm, {
    id: undefined,
    title: "",
    content: "",
    audience: props.audience,
    isTop: 0,
    status: 0,
    publishTime: "",
  });
  dialogVisible.value = true;
  setTimeout(() => noticeFormRef.value?.clearValidate(), 100);
};

const handleEdit = (row) => {
  isEdit.value = true;
  Object.assign(noticeForm, {
    id: row.id,
    title: row.title,
    content: row.content,
    audience: row.audience === 2 ? 2 : 1,
    isTop: row.isTop,
    status: row.status,
    publishTime: row.publishTime || "",
  });
  dialogVisible.value = true;
  setTimeout(() => noticeFormRef.value?.clearValidate(), 100);
};

const handleToggleTop = async (row) => {
  const newTopStatus = row.isTop === 1 ? 0 : 1;
  const actionText = newTopStatus === 1 ? "置顶" : "取消置顶";
  try {
    const res = await updateAdminArticle({
      id: row.id,
      title: row.title,
      content: row.content,
      isTop: newTopStatus,
      status: row.status,
      audience: row.audience === 2 ? 2 : 1,
      publishTime: row.publishTime,
    });
    if (res.code === 200 || res.data?.code === 200) {
      row.isTop = newTopStatus;
      ElMessage.success(`${actionText}成功`);
    }
  } catch (error) {
    ElMessage.error(`${actionText}失败：` + error.message);
  }
};

const handleToggleStatus = async (row) => {
  const newStatus = row.status === 0 ? 1 : 0;
  const actionText = newStatus === 0 ? "发布" : "取消发布";

  ElMessageBox.confirm(`确定要${actionText}公告《${row.title}》吗？`, "提示", {
    confirmButtonText: "确定",
    cancelButtonText: "取消",
    type: "warning",
  })
    .then(async () => {
      try {
        const submitData = {
          id: row.id,
          title: row.title,
          content: row.content,
          isTop: row.isTop,
          status: newStatus,
          audience: row.audience === 2 ? 2 : 1,
          publishTime:
            newStatus === 0
              ? row.publishTime || new Date().toISOString().slice(0, 19).replace("T", " ")
              : row.publishTime,
        };
        const res = await updateAdminArticle(submitData);
        if (res.code === 200 || res.data?.code === 200) {
          row.status = newStatus;
          if (newStatus === 0 && !row.publishTime) row.publishTime = submitData.publishTime;
          ElMessage.success(`${actionText}成功`);
        }
      } catch (error) {
        ElMessage.error(`${actionText}失败：` + error.message);
      }
    })
    .catch(() => {});
};

const handleSearch = () => {
  currentPage.value = 1;
  fetchNoticeList();
};

const resetSearch = () => {
  searchForm.keyword = "";
  searchForm.status = "";
  searchForm.isTop = "";
  currentPage.value = 1;
  fetchNoticeList();
};

const handleCurrentChange = (newPage) => {
  currentPage.value = newPage;
  fetchNoticeList();
};

const handleSizeChange = (newSize) => {
  pageSize.value = newSize;
  currentPage.value = 1;
  fetchNoticeList();
};

const submitNoticeForm = () => {
  if (!noticeFormRef.value) return;
  noticeFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        submitLoading.value = true;
        const submitData = { ...noticeForm };
        if (submitData.audience !== 1 && submitData.audience !== 2) {
          submitData.audience = props.audience;
        }
        if (submitData.status === 0 && !submitData.publishTime) {
          const now = new Date();
          submitData.publishTime = now.toISOString().slice(0, 19).replace("T", " ");
        }
        const apiCall = isEdit.value ? updateAdminArticle : addAdminArticle;
        const res = await apiCall(submitData);
        if (res.code === 200 || res.data?.code === 200) {
          ElMessage.success(isEdit.value ? "更新成功" : "添加成功");
          dialogVisible.value = false;
          emit("changed");
        } else {
          ElMessage.error(res.message || res.data?.message || "操作失败");
        }
      } catch (error) {
        console.error("提交公告失败:", error);
        ElMessage.error(`${isEdit.value ? "更新" : "添加"}失败: ${error.message || "未知错误"}`);
      } finally {
        submitLoading.value = false;
      }
    }
  });
};

const handleDelete = (row) => {
  ElMessageBox.confirm(`确定要删除公告《${row.title}》吗？此操作不可恢复！`, "删除确认", {
    confirmButtonText: "确定删除",
    cancelButtonText: "取消",
    type: "warning",
    confirmButtonClass: "el-button--danger",
  })
    .then(async () => {
      try {
        const res = await deleteAdminArticle(row.id);
        if (res.code === 200 || res.data?.code === 200) {
          ElMessage.success("删除成功");
          emit("changed");
        } else {
          ElMessage.error(res.message || res.data?.message || "删除失败");
        }
      } catch (error) {
        console.error("删除公告失败:", error);
        ElMessage.error("删除失败：" + (error.message || "未知错误"));
      }
    })
    .catch(() => {});
};
</script>

<style lang="scss" scoped>
.notice-panel {
  .panel-toolbar {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 14px;
  }

  .search-form {
    margin-bottom: 14px;
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }

  .notice-detail {
    .notice-content {
      line-height: 1.8;
      white-space: pre-wrap;
      word-break: break-word;
      padding: 15px;
      background-color: #f5f7fa;
      border-radius: 4px;
      max-height: 300px;
      overflow-y: auto;
    }
  }

  .form-tip {
    font-size: 12px;
    color: #909399;
    margin-top: 5px;
    line-height: 1.5;
  }

  :deep(.el-table) {
    .el-button + .el-button {
      margin-left: 0;
    }
  }
}
</style>

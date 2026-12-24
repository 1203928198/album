<template>
  <div class="shop-popularity-container">
    <!-- 人气统计概览 -->
    <el-row :gutter="20" class="stats-row">
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-body">
            <div class="stat-icon stat-icon--shops">
              <el-icon><Shop /></el-icon>
            </div>
            <div class="stat-content">
              <div class="stat-title">用户总数</div>
              <div class="stat-value">{{ stats.totalUsers }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-body">
            <div class="stat-icon stat-icon--configured">
              <el-icon><Setting /></el-icon>
            </div>
            <div class="stat-content">
              <div class="stat-title">单店配置数</div>
              <div class="stat-value">{{ stats.configuredShops }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-body">
            <div class="stat-icon stat-icon--base">
              <el-icon><TrendCharts /></el-icon>
            </div>
            <div class="stat-content">
              <div class="stat-title">调整基数总和</div>
              <div class="stat-value">{{ formatNumber(stats.totalBaseVisitCount) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-body">
            <div class="stat-icon stat-icon--popularity">
              <el-icon><View /></el-icon>
            </div>
            <div class="stat-content">
              <div class="stat-title">人气总和</div>
              <div class="stat-value">{{ formatNumber(stats.totalPopularity) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card>
      <template #header>
        <div class="card-header">
          <span>店铺人气配置</span>
          <el-button type="primary" @click="handleOpenGlobalConfig">
            全局默认基数
          </el-button>
        </div>
      </template>

      <el-alert
        title="规则说明"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      >
        <template #default>
          店铺人气 = 真实访问量 + 店铺单独基数；若店铺未单独配置，则使用全局默认基数。
        </template>
      </el-alert>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="店主用户名/昵称/手机/邮箱"
            clearable
            style="width: 220px"
          />
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="searchForm.nickname"
            placeholder="昵称单独搜索"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="searchForm.shopName"
            placeholder="店铺名搜索"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item>
          <el-select
            v-model="searchForm.status"
            placeholder="账号状态"
            clearable
            style="width: 120px"
          >
            <el-option label="全部" value="" />
            <el-option label="正常" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select
            v-model="searchForm.baseSource"
            placeholder="配置状态"
            clearable
            style="width: 120px"
          >
            <el-option label="全部" value="" />
            <el-option label="单店配置" value="custom" />
            <el-option label="跟随全局" value="global" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="shopList" v-loading="loading" style="width: 100%">
        <el-table-column prop="shopName" label="店铺名称" min-width="180">
          <template #default="scope">
            <span>{{ scope.row.shopName || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="店主" min-width="160">
          <template #default="scope">
            <div class="avatar-name">
              <el-avatar :size="24" :src="resolveAvatarSrc(scope.row)">
                {{ getAvatarInitial(scope.row) }}
              </el-avatar>
              <span class="name">{{ scope.row.username || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="nickname" label="昵称" min-width="120">
          <template #default="scope">
            <span>{{ scope.row.nickname || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" min-width="130" />
        <el-table-column label="状态" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.status === 1 ? 'success' : 'danger'">
              {{ scope.row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="配置状态" width="110">
          <template #default="scope">
            <el-tag v-if="!scope.row.shopName" type="info">暂无店铺</el-tag>
            <el-tag v-else-if="scope.row.baseVisitCount === null || scope.row.baseVisitCount === undefined" type="warning">
              跟随全局
            </el-tag>
            <el-tag v-else type="success">单店配置</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="店铺基数" width="120">
          <template #default="scope">
            <span v-if="scope.row.baseVisitCountLoading">加载中...</span>
            <span v-else>{{
              formatPopularityValue(
                scope.row.effectiveBaseVisitCount ?? scope.row.baseVisitCount
              )
            }}</span>
          </template>
        </el-table-column>
        <el-table-column label="当前人气" width="120">
          <template #default="scope">
            <span v-if="scope.row.baseVisitCountLoading">加载中...</span>
            <span v-else>{{ formatPopularityValue(scope.row.currentPopularity) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="scope">
            <el-button
              type="primary"
              link
              :disabled="!scope.row.shopName"
              @click="handleEditShopBase(scope.row)"
            >
              配置店铺基数
            </el-button>
            <el-button
              type="warning"
              link
              :disabled="!scope.row.shopName || scope.row.baseVisitCount === null || scope.row.baseVisitCount === undefined"
              @click="handleResetToGlobal(scope.row)"
            >
              恢复全局
            </el-button>
            <el-button
              type="info"
              link
              :disabled="!scope.row.shopName"
              @click="handleViewHistory(scope.row)"
            >
              历史
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :pager-count="5"
          background
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 全局调整历史 -->
    <el-card style="margin-top: 20px">
      <template #header>
        <div class="card-header">
          <span>人气调整历史记录</span>
          <el-button @click="fetchGlobalHistory" :loading="historyLoading">
            刷新
          </el-button>
        </div>
      </template>

      <el-form :inline="true" :model="historySearchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="historySearchForm.keyword"
            placeholder="店主/昵称/店铺名搜索"
            clearable
            style="width: 220px"
            @clear="historyCurrentPage = 1; fetchGlobalHistory()"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="historyCurrentPage = 1; fetchGlobalHistory()">搜索</el-button>
          <el-button @click="resetHistorySearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table
        :data="historyList"
        v-loading="historyLoading"
        style="width: 100%"
        empty-text="暂无调整记录"
      >
        <el-table-column label="店铺" min-width="160">
          <template #default="scope">
            {{ getHistoryShopName(scope.row) }}
          </template>
        </el-table-column>
        <el-table-column label="店主" min-width="160">
          <template #default="scope">
            <div class="avatar-name">
              <el-avatar :size="24" :src="resolveAvatarSrc(scope.row)">
                {{ getAvatarInitial(scope.row) }}
              </el-avatar>
              <span class="name">{{ getHistoryUsername(scope.row) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="昵称" min-width="120">
          <template #default="scope">
            {{ getHistoryNickname(scope.row) }}
          </template>
        </el-table-column>
        <el-table-column label="变更值" width="110">
          <template #default="scope">
            <span :class="['record-delta', getRecordDeltaClass(scope.row)]">
              {{ formatRecordDelta(scope.row) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="变更前" width="110">
          <template #default="scope">
            {{ formatPopularityValue(getRecordBeforeValue(scope.row)) }}
          </template>
        </el-table-column>
        <el-table-column label="变更后" width="110">
          <template #default="scope">
            {{ formatPopularityValue(getRecordAfterValue(scope.row)) }}
          </template>
        </el-table-column>
        <el-table-column label="操作人" min-width="120">
          <template #default="scope">
            {{ getRecordOperator(scope.row) }}
          </template>
        </el-table-column>
        <el-table-column label="时间" min-width="160">
          <template #default="scope">
            {{ formatRecordTime(scope.row) }}
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="200" show-overflow-tooltip>
          <template #default="scope">
            {{ getRecordRemark(scope.row) }}
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="historyCurrentPage"
          v-model:page-size="historyPageSize"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="historyTotal"
          :pager-count="5"
          background
          @size-change="handleHistorySizeChange"
          @current-change="handleHistoryCurrentChange"
        />
      </div>
    </el-card>

    <!-- 全局默认基数弹窗 -->
    <el-dialog
      v-model="globalDialogVisible"
      title="全局默认店铺人气基数"
      width="500px"
    >
      <el-form ref="globalFormRef" :model="globalForm" :rules="globalRules" label-width="130px">
        <el-form-item label="全局默认基数" prop="globalVisitCount">
          <el-input-number
            v-model="globalForm.globalVisitCount"
            :min="0"
            :step="100"
            :precision="0"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="globalDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="globalSubmitting" @click="submitGlobalConfig">
            保存
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 配置店铺基数弹窗 -->
    <el-dialog
      v-model="shopDialogVisible"
      title="配置店铺人气基数"
      width="520px"
    >
      <el-form ref="shopFormRef" :model="shopForm" :rules="shopRules" label-width="120px">
        <el-form-item label="店铺">
          <span>{{ shopForm.shopName || '-' }}</span>
        </el-form-item>
        <el-form-item label="店主">
          <span>{{ shopForm.username || '-' }}</span>
        </el-form-item>
        <el-form-item label="店铺基数">
          <el-input-number
            v-model="shopForm.effectiveBaseVisitCount"
            :controls="false"
            :precision="0"
            disabled
            style="width: 100%"
          />
          <div class="shop-adjust-tip">
            {{
              shopForm.baseVisitCount === null || shopForm.baseVisitCount === undefined
                ? "未单独配置，当前按全局默认基数计算"
                : "已单独配置"
            }}，基数只读；如需调整请使用下方增减值。
          </div>
        </el-form-item>
        <el-form-item label="增减值">
          <el-input-number
            v-model="shopForm.adjustDelta"
            :step="100"
            :precision="0"
            style="width: 100%"
            placeholder="支持 -1000 / +1000"
          />
          <div class="shop-adjust-actions">
            <el-button :loading="shopSubmitting" @click="applyShopAdjustDelta">
              按增减值调整
            </el-button>
            <el-button :loading="shopSubmitting" @click="applyShopAdjustAction('increase')">
              增加基数
            </el-button>
            <el-button :loading="shopSubmitting" @click="applyShopAdjustAction('decrease')">
              减少基数
            </el-button>
          </div>
          <div class="shop-adjust-tip">
            店铺基数 = 当前基数（店铺未单独配置时按全局默认基数）+ 本次增减值；
            支持直接输入负数/正数，也可以输入正数后点击"增加基数 / 减少基数"。
          </div>
        </el-form-item>
        <el-form-item label="当前人气">
          <span>{{ formatPopularityValue(shopForm.currentPopularity) }}</span>
        </el-form-item>
        <el-form-item>
          <el-button link type="warning" @click="shopForm.baseVisitCount = null">
            清空单店配置，恢复跟随全局
          </el-button>
        </el-form-item>
      </el-form>
      <el-divider content-position="left">该店加减记录</el-divider>
      <el-table
        :data="shopRecordList"
        v-loading="shopRecordLoading"
        size="small"
        max-height="320"
        empty-text="暂无加减记录"
      >
        <el-table-column type="index" label="#" width="56" />
        <el-table-column label="变更值" width="100">
          <template #default="scope">
            <span :class="['record-delta', getRecordDeltaClass(scope.row)]">
              {{ formatRecordDelta(scope.row) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="变更前" min-width="100">
          <template #default="scope">
            {{ formatPopularityValue(getRecordBeforeValue(scope.row)) }}
          </template>
        </el-table-column>
        <el-table-column label="变更后" min-width="100">
          <template #default="scope">
            {{ formatPopularityValue(getRecordAfterValue(scope.row)) }}
          </template>
        </el-table-column>
        <el-table-column label="操作人" min-width="120">
          <template #default="scope">
            {{ getRecordOperator(scope.row) }}
          </template>
        </el-table-column>
        <el-table-column label="时间" min-width="160">
          <template #default="scope">
            {{ formatRecordTime(scope.row) }}
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="180" show-overflow-tooltip>
          <template #default="scope">
            {{ getRecordRemark(scope.row) }}
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="shopDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="shopSubmitting" @click="submitShopConfig">
            保存
          </el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import default_avatar from "@/assets/默认头像.svg";
import axios from "@/utils/request";
import {
  adjustUserBaseVisitCount,
  addSystemConfig,
  getPopularityAdjustHistory,
  getShopPopularityStatistics,
  getSystemConfigByKey,
  getUserBaseVisitCount,
  getUserList,
  getUserStatistics,
  setUserBaseVisitCount,
} from "@/api";

// ==================== 搜索 & 列表 ====================
const searchForm = reactive({
  keyword: "",
  nickname: "",
  shopName: "",
  status: "",
  baseSource: "",
});

const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);
const shopList = ref([]);

// ==================== 统计概览 ====================
// 全量人气汇总：由后端 SQL 聚合，固定值，不传任何搜索条件，不随搜索结果变化
const popularityStats = ref(null);

const fetchPopularityStatistics = async () => {
  try {
    const res = await getShopPopularityStatistics();
    popularityStats.value =
      res?.data?.code === 200 && res.data.data ? res.data.data : null;
  } catch (error) {
    popularityStats.value = null;
  }
};

// 全量用户总数：来自用户统计接口，与搜索条件、分页结果无关
const totalUserCount = ref(null);

const fetchUserStatistics = async () => {
  try {
    const res = await getUserStatistics();
    totalUserCount.value =
      res?.data?.code === 200 && res.data.data
        ? Number(res.data.data.totalUsers) || 0
        : null;
  } catch (error) {
    totalUserCount.value = null;
  }
};

const stats = computed(() => {
  const list = shopList.value || [];
  let totalBaseVisitCount = 0;
  let totalPopularity = 0;
  let configured = 0;
  list.forEach((item) => {
    if (item.shopName) {
      if (
        item.baseVisitCount !== null &&
        item.baseVisitCount !== undefined
      ) {
        configured++;
        totalBaseVisitCount += Number(item.baseVisitCount) || 0;
      }
      totalPopularity += Number(item.currentPopularity) || 0;
    }
  });
  return {
    // 全部用户数：取用户统计接口的全量值，不依赖列表查询结果/搜索条件
    totalUsers: totalUserCount.value ?? total.value,
    // 当前仍单独配置基数的用户数（后端全量聚合），取不到时降级为当前页统计
    configuredShops: popularityStats.value
      ? Number(popularityStats.value.customBaseMerchantCount) || 0
      : configured,
    // 调整基数总和取后端全量聚合值：全部手动配置过基数的店铺的基数之和
    // （跟随全局的店铺使用全局默认基数，不计入），取不到时降级为当前页合计
    totalBaseVisitCount: popularityStats.value
      ? Number(popularityStats.value.configuredBaseTotal) || 0
      : totalBaseVisitCount,
    // 人气总和取后端全量聚合值（全部用户），取不到时降级为当前页合计
    totalPopularity: popularityStats.value
      ? Number(popularityStats.value.currentPopularityTotal) || 0
      : totalPopularity,
  };
});

const formatNumber = (val) => {
  if (val === null || val === undefined) return "-";
  const num = Number(val);
  if (Number.isNaN(num)) return "-";
  return num.toLocaleString();
};

// ==================== 头像 ====================
// 后端 avatarUrl 已是可访问地址；仍为相对路径时拼接基础域名
const normalizeImageUrl = (url) => {
  if (!url) return "";
  const trimmed = String(url).trim();
  if (!trimmed) return "";
  if (/^(https?:)?\/\//i.test(trimmed)) return trimmed;
  const base = (axios.defaults?.baseURL || "").replace(/\/+$/, "");
  return base + (trimmed.startsWith("/") ? trimmed : "/" + trimmed);
};

const resolveAvatarSrc = (row = {}) => normalizeImageUrl(row.avatarUrl) || default_avatar;

const getAvatarInitial = (row = {}) => {
  const name = row.nickname || row.username || "";
  return name ? name.charAt(0).toUpperCase() : "U";
};

// ==================== 全局历史记录 ====================
const historySearchForm = reactive({
  keyword: "",
});
const historyCurrentPage = ref(1);
const historyPageSize = ref(10);
const historyTotal = ref(0);
const historyLoading = ref(false);
const historyList = ref([]);

const normalizeHistoryRecordList = (payload) => {
  if (!payload || typeof payload !== "object") return [];
  const candidates = [
    payload.records,
    payload.list,
    payload.items,
    payload.adjustRecords,
    payload.logs,
    payload.logList,
    payload.page?.records,
    payload.data?.records,
    payload.data?.list,
  ];
  for (const candidate of candidates) {
    if (Array.isArray(candidate)) {
      return candidate;
    }
  }
  return [];
};

const getHistoryShopName = (record = {}) =>
  pickValueByKeys(record, ["shopName", "storeName", "merchantName", "userShopName"]) || "-";

const getHistoryUsername = (record = {}) =>
  pickValueByKeys(record, ["username", "userName", "ownerName", "merchantUsername"]) || "-";

const getHistoryNickname = (record = {}) =>
  pickValueByKeys(record, ["nickname", "ownerNickname", "userNickname"]) || "-";

const fetchGlobalHistory = async () => {
  historyLoading.value = true;
  try {
    const res = await getPopularityAdjustHistory({
      page: historyCurrentPage.value,
      size: historyPageSize.value,
      keyword: historySearchForm.keyword || undefined,
    });
    if (res?.data?.code === 200 && res.data.data) {
      historyList.value = normalizeHistoryRecordList(res.data.data);
      historyTotal.value = Number(res.data.data.total) || 0;
    } else {
      historyList.value = [];
      historyTotal.value = 0;
    }
  } catch (error) {
    historyList.value = [];
    historyTotal.value = 0;
  } finally {
    historyLoading.value = false;
  }
};

const resetHistorySearch = () => {
  historySearchForm.keyword = "";
  historyCurrentPage.value = 1;
  fetchGlobalHistory();
};

const handleHistoryCurrentChange = (page) => {
  historyCurrentPage.value = page;
  fetchGlobalHistory();
};

const handleHistorySizeChange = (size) => {
  historyPageSize.value = size;
  historyCurrentPage.value = 1;
  fetchGlobalHistory();
};

// ==================== 全局默认基数 ====================
const globalDialogVisible = ref(false);
const globalFormRef = ref(null);
const globalSubmitting = ref(false);
const globalForm = reactive({
  globalVisitCount: 0,
});
const globalRules = {
  globalVisitCount: [
    { required: true, message: "请输入全局默认基数", trigger: "blur" },
    { type: "number", min: 0, message: "基数不能为负数", trigger: "blur" },
  ],
};

// ==================== 单店配置 ====================
const shopDialogVisible = ref(false);
const shopFormRef = ref(null);
const shopSubmitting = ref(false);
const shopRecordLoading = ref(false);
const shopRecordList = ref([]);
const shopForm = reactive({
  userId: null,
  username: "",
  shopName: "",
  baseVisitCount: null,
  // 当前生效基数（跟随全局时取全局默认值），只读展示
  effectiveBaseVisitCount: null,
  // 打开弹窗时的配置值，用于判断是否需要提交变更
  originBaseVisitCount: null,
  currentPopularity: null,
  adjustDelta: 0,
});
const shopRules = {
  baseVisitCount: [
    {
      validator: (rule, value, callback) => {
        if (value === null || value === undefined || value === "") {
          callback();
          return;
        }
        if (typeof value !== "number" || value < 0) {
          callback(new Error("店铺基数不能为负数"));
          return;
        }
        callback();
      },
      trigger: "blur",
    },
  ],
};

// ==================== 工具函数 ====================
const toOptionalNumber = (value) => {
  if (value === null || value === undefined || value === "") return null;
  const parsed = Number(value);
  return Number.isNaN(parsed) ? null : parsed;
};

const pickValueByKeys = (source, keys) => {
  if (!source || typeof source !== "object") return null;
  for (const key of keys) {
    if (source[key] !== null && source[key] !== undefined && source[key] !== "") {
      return source[key];
    }
  }
  return null;
};

const getRowCurrentPopularity = (row = {}) =>
  toOptionalNumber(
    pickValueByKeys(row, [
      "currentPopularity",
      "currentVisitCount",
      "shopVisitCount",
      "visitCount",
      "displayVisitCount",
      "finalVisitCount",
      "totalVisitCount",
      "popularity",
    ])
  );

const normalizeRecordList = (payload) => {
  if (!payload || typeof payload !== "object") return [];
  const candidates = [
    payload.records,
    payload.list,
    payload.items,
    payload.historyList,
    payload.adjustRecords,
    payload.logs,
    payload.logList,
    payload.page?.records,
    payload.data?.records,
    payload.data?.list,
  ];
  for (const candidate of candidates) {
    if (Array.isArray(candidate)) {
      return candidate;
    }
  }
  return [];
};

const normalizeShopPopularityDetail = (payload, row = {}) => {
  if (typeof payload === "number" || typeof payload === "string") {
    return {
      baseVisitCount: toOptionalNumber(payload),
      effectiveBaseVisitCount: toOptionalNumber(payload),
      currentPopularity: getRowCurrentPopularity(row),
      records: [],
    };
  }

  if (!payload || typeof payload !== "object") {
    return {
      baseVisitCount: null,
      effectiveBaseVisitCount: null,
      currentPopularity: getRowCurrentPopularity(row),
      records: [],
    };
  }

  return {
    baseVisitCount: toOptionalNumber(
      pickValueByKeys(payload, [
        "baseVisitCount",
        "visitBaseCount",
        "baseCount",
        "shopBaseVisitCount",
      ])
    ),
    effectiveBaseVisitCount: toOptionalNumber(
      pickValueByKeys(payload, [
        "effectiveBaseVisitCount",
        "effectiveBaseCount",
        "effectiveBase",
      ])
    ),
    currentPopularity:
      toOptionalNumber(
        pickValueByKeys(payload, [
          "currentPopularity",
          "currentVisitCount",
          "shopVisitCount",
          "visitCount",
          "displayVisitCount",
          "finalVisitCount",
          "totalVisitCount",
          "popularity",
        ])
      ) ?? getRowCurrentPopularity(row),
    records: normalizeRecordList(payload),
  };
};

const formatPopularityValue = (value) => {
  const parsed = toOptionalNumber(value);
  return parsed === null ? "-" : parsed;
};

const formatRecordDelta = (record = {}) => {
  const delta = toOptionalNumber(
    pickValueByKeys(record, ["delta", "adjustDelta", "changeValue", "changeAmount", "amount"])
  );
  if (delta === null) return "-";
  return delta > 0 ? `+${delta}` : `${delta}`;
};

const getRecordDeltaClass = (record = {}) => {
  const delta = toOptionalNumber(
    pickValueByKeys(record, ["delta", "adjustDelta", "changeValue", "changeAmount", "amount"])
  );
  if (delta === null || delta === 0) return "";
  return delta > 0 ? "record-delta--positive" : "record-delta--negative";
};

const getRecordBeforeValue = (record = {}) =>
  pickValueByKeys(record, ["beforeValue", "beforeCount", "oldValue", "previousValue", "beforeBaseVisitCount"]);

const getRecordAfterValue = (record = {}) =>
  pickValueByKeys(record, ["afterValue", "afterCount", "newValue", "currentValue", "afterBaseVisitCount"]);

const getRecordOperator = (record = {}) =>
  pickValueByKeys(record, ["operatorName", "operator", "createBy", "creatorName", "updatedBy"]) || "-";

const getRecordRemark = (record = {}) =>
  pickValueByKeys(record, ["remark", "reason", "description", "note"]) || "-";

const formatRecordTime = (record = {}) =>
  pickValueByKeys(record, ["createTime", "createdAt", "operateTime", "operationTime", "updateTime"]) || "-";

// ==================== 数据加载 ====================
const fetchShopBaseVisitCount = async (userId, row) => {
  const res = await getUserBaseVisitCount(userId);
  if (res?.data?.code === 200) {
    return normalizeShopPopularityDetail(res.data.data, row);
  }
  return normalizeShopPopularityDetail(null, row);
};

const hydrateShopBaseVisitCounts = async (rows) => {
  await Promise.all(
    rows.map(async (row) => {
      row.baseVisitCountLoading = true;
      try {
        if (!row.shopName) {
          row.baseVisitCount = null;
          row.effectiveBaseVisitCount = null;
          row.currentPopularity = null;
          return;
        }
        const detail = await fetchShopBaseVisitCount(row.id, row);
        row.baseVisitCount = detail.baseVisitCount;
        row.effectiveBaseVisitCount = detail.effectiveBaseVisitCount ?? detail.baseVisitCount;
        row.currentPopularity = detail.currentPopularity;
      } catch (error) {
        row.baseVisitCount = null;
        row.effectiveBaseVisitCount = null;
        row.currentPopularity = getRowCurrentPopularity(row);
      } finally {
        row.baseVisitCountLoading = false;
      }
    })
  );
};

const fetchShopList = async () => {
  loading.value = true;
  try {
    const statsPromise = fetchPopularityStatistics();
    const userStatsPromise = fetchUserStatistics();
    const keyword = searchForm.keyword || searchForm.nickname;
    const res = await getUserList({
      page: currentPage.value,
      size: pageSize.value,
      keyword,
      nickname: searchForm.nickname,
      shopName: searchForm.shopName,
      status: searchForm.status,
      baseSource: searchForm.baseSource,
      isMerchant: 1,
    });

    if (res?.data?.code === 200 && res.data.data) {
      const items = Array.isArray(res.data.data.items) ? res.data.data.items : [];
      shopList.value = items.map((item) => ({
        ...item,
        baseVisitCount: null,
        effectiveBaseVisitCount: item.effectiveBaseVisitCount ?? null,
        currentPopularity: getRowCurrentPopularity(item),
        baseVisitCountLoading: !!item.shopName,
      }));
      total.value = Number(res.data.data.total) || 0;
      await hydrateShopBaseVisitCounts(shopList.value);
    } else {
      shopList.value = [];
      total.value = 0;
      ElMessage.error(res?.data?.message || "获取店铺列表失败");
    }
    await Promise.all([statsPromise, userStatsPromise]);
  } catch (error) {
    shopList.value = [];
    total.value = 0;
    ElMessage.error("获取店铺列表失败");
  } finally {
    loading.value = false;
  }
};

// ==================== 搜索交互 ====================
const handleSearch = () => {
  currentPage.value = 1;
  fetchShopList();
};

const resetSearch = () => {
  searchForm.keyword = "";
  searchForm.nickname = "";
  searchForm.shopName = "";
  searchForm.status = "";
  searchForm.baseSource = "";
  currentPage.value = 1;
  fetchShopList();
};

const handleCurrentChange = (page) => {
  currentPage.value = page;
  fetchShopList();
};

const handleSizeChange = (size) => {
  pageSize.value = size;
  currentPage.value = 1;
  fetchShopList();
};

// ==================== 全局默认基数 ====================
const handleOpenGlobalConfig = async () => {
  globalDialogVisible.value = true;
  try {
    const res = await getSystemConfigByKey("global_default_visit_count");
    const value = res?.data?.code === 200 ? res.data.data : "0";
    const parsed = parseInt((value || "0").trim(), 10);
    globalForm.globalVisitCount = Number.isNaN(parsed) ? 0 : parsed;
  } catch (error) {
    globalForm.globalVisitCount = 0;
  }
};

const submitGlobalConfig = async () => {
  if (!globalFormRef.value) return;
  await globalFormRef.value.validate(async (valid) => {
    if (!valid) return;
    try {
      globalSubmitting.value = true;
      const res = await addSystemConfig([
        {
          configKey: "global_default_visit_count",
          configValue: String(globalForm.globalVisitCount),
        },
      ]);
      if (res?.data?.code === 200) {
        await fetchPopularityStatistics();
        ElMessage.success("全局默认基数已更新");
        globalDialogVisible.value = false;
      } else {
        ElMessage.error(res?.data?.message || "保存失败");
      }
    } catch (error) {
      ElMessage.error("保存失败，请稍后重试");
    } finally {
      globalSubmitting.value = false;
    }
  });
};

// ==================== 单店配置弹窗 ====================
const handleEditShopBase = (row) => {
  shopForm.userId = row.id;
  shopForm.username = row.username || "";
  shopForm.shopName = row.shopName || "";
  shopForm.baseVisitCount = row.baseVisitCount;
  shopForm.effectiveBaseVisitCount = row.effectiveBaseVisitCount ?? row.baseVisitCount;
  shopForm.originBaseVisitCount = row.baseVisitCount;
  shopForm.currentPopularity = row.currentPopularity;
  shopForm.adjustDelta = 0;
  shopDialogVisible.value = true;
  loadShopDialogDetail(row);
};

const handleViewHistory = (row) => {
  shopForm.userId = row.id;
  shopForm.username = row.username || "";
  shopForm.shopName = row.shopName || "";
  shopForm.baseVisitCount = row.baseVisitCount;
  shopForm.effectiveBaseVisitCount = row.effectiveBaseVisitCount ?? row.baseVisitCount;
  shopForm.originBaseVisitCount = row.baseVisitCount;
  shopForm.currentPopularity = row.currentPopularity;
  shopForm.adjustDelta = 0;
  shopDialogVisible.value = true;
  loadShopDialogDetail(row);
};

const refreshRowBaseVisitCount = async (row) => {
  row.baseVisitCountLoading = true;
  try {
    const detail = await fetchShopBaseVisitCount(row.id, row);
    row.baseVisitCount = detail.baseVisitCount;
    row.effectiveBaseVisitCount = detail.effectiveBaseVisitCount ?? detail.baseVisitCount;
    row.currentPopularity = detail.currentPopularity;
  } catch (error) {
    row.baseVisitCount = null;
    row.effectiveBaseVisitCount = null;
    row.currentPopularity = getRowCurrentPopularity(row);
  } finally {
    row.baseVisitCountLoading = false;
  }
};

// 该店加减记录：单店详情接口不返回调整日志，改用历史接口按 userId 查询
const fetchShopRecords = async () => {
  try {
    const res = await getPopularityAdjustHistory({
      page: 1,
      size: 50,
      userId: shopForm.userId,
    });
    const records =
      res?.data?.code === 200 && res.data.data
        ? normalizeHistoryRecordList(res.data.data)
        : [];
    shopRecordList.value = records;
  } catch (error) {
    shopRecordList.value = [];
  }
};

const loadShopDialogDetail = async (row) => {
  if (!shopForm.userId) return;
  shopRecordLoading.value = true;
  try {
    const detail = await fetchShopBaseVisitCount(shopForm.userId, row);
    shopForm.baseVisitCount = detail.baseVisitCount;
    shopForm.effectiveBaseVisitCount = detail.effectiveBaseVisitCount ?? detail.baseVisitCount;
    shopForm.currentPopularity = detail.currentPopularity;
    // 同步刷新列表对应行，保证列表中的基数/当前人气与弹窗一致
    if (row) {
      row.baseVisitCount = detail.baseVisitCount;
      row.effectiveBaseVisitCount = detail.effectiveBaseVisitCount ?? detail.baseVisitCount;
      row.currentPopularity = detail.currentPopularity;
    }
    await fetchShopRecords();
  } catch (error) {
    shopRecordList.value = [];
  } finally {
    shopRecordLoading.value = false;
  }
};

const submitShopConfig = async () => {
  if (Number(shopForm.adjustDelta) !== 0) {
    await applyShopAdjustDelta();
    if (!shopSubmitting.value) {
      shopDialogVisible.value = false;
      shopForm.adjustDelta = 0;
    }
    return;
  }
  // 店铺基数已改为只读，未做变更时不再提交，避免把已有配置清空
  if (shopForm.baseVisitCount === shopForm.originBaseVisitCount) {
    ElMessage.warning("店铺基数为只读，请输入增减值后再保存");
    return;
  }
  if (!shopFormRef.value) return;
  await shopFormRef.value.validate(async (valid) => {
    if (!valid) return;
    try {
      shopSubmitting.value = true;
      const res = await setUserBaseVisitCount(shopForm.userId, shopForm.baseVisitCount);
      if (res?.data?.code === 200) {
        // 重新查询该店详情，同时刷新弹窗与列表行（基数、当前人气、加减记录）
        const row = shopList.value.find((item) => item.id === shopForm.userId);
        await loadShopDialogDetail(row);
        await fetchPopularityStatistics();
        ElMessage.success(shopForm.baseVisitCount === null ? "已恢复跟随全局" : "店铺基数已更新");
        shopDialogVisible.value = false;
        shopForm.adjustDelta = 0;
      } else {
        ElMessage.error(res?.data?.message || "保存失败");
      }
    } catch (error) {
      ElMessage.error("保存失败，请稍后重试");
    } finally {
      shopSubmitting.value = false;
    }
  });
};

const syncShopRowBaseVisitCount = (userId, value) => {
  const row = shopList.value.find((item) => item.id === userId);
  if (row) {
    row.baseVisitCount = value;
  }
};

const submitShopAdjustDelta = async (delta) => {
  try {
    shopSubmitting.value = true;
    const res = await adjustUserBaseVisitCount(shopForm.userId, delta);
    if (res?.data?.code === 200) {
      const detail = normalizeShopPopularityDetail(res.data.data, {
        currentPopularity: shopForm.currentPopularity,
      });
      const nextValue = detail.baseVisitCount ?? 0;
      shopForm.baseVisitCount = nextValue;
      syncShopRowBaseVisitCount(shopForm.userId, nextValue);
      // 调整接口只返回新基数，当前人气需要重新查询该店详情
      const row = shopList.value.find((item) => item.id === shopForm.userId);
      await loadShopDialogDetail(row);
      if (row) {
        shopForm.baseVisitCount = row.baseVisitCount ?? nextValue;
        shopForm.effectiveBaseVisitCount = row.baseVisitCount ?? nextValue;
        shopForm.currentPopularity = row.currentPopularity;
      }
      // 调整后基数已变更，同步基准值，避免再次提交重复变更
      shopForm.originBaseVisitCount = shopForm.baseVisitCount;
      await fetchPopularityStatistics();
      ElMessage.success(`店铺基数已调整为 ${nextValue}`);
      shopForm.adjustDelta = 0;
    } else {
      ElMessage.error(res?.data?.message || "调整失败");
    }
  } catch (error) {
    ElMessage.error("调整失败，请稍后重试");
  } finally {
    shopSubmitting.value = false;
  }
};

const applyShopAdjustDelta = async () => {
  const delta = Number(shopForm.adjustDelta) || 0;
  if (delta === 0) {
    ElMessage.warning("请输入非 0 的增减值");
    return;
  }
  await submitShopAdjustDelta(delta);
};

const applyShopAdjustAction = async (action) => {
  const step = Math.abs(Number(shopForm.adjustDelta) || 0);
  if (step === 0) {
    ElMessage.warning("请输入正数后再执行增加/减少");
    return;
  }
  await submitShopAdjustDelta(action === "decrease" ? -step : step);
};

const handleResetToGlobal = async (row) => {
  try {
    await ElMessageBox.confirm(
      `确定将店铺"${row.shopName}"恢复为跟随全局默认基数吗？`,
      "提示",
      {
        confirmButtonText: "确定",
        cancelButtonText: "取消",
        type: "warning",
      }
    );

    const res = await setUserBaseVisitCount(row.id, null);
    if (res?.data?.code === 200) {
      await refreshRowBaseVisitCount(row);
      await fetchPopularityStatistics();
      ElMessage.success("已恢复跟随全局");
    } else {
      ElMessage.error(res?.data?.message || "操作失败");
    }
  } catch (error) {
    if (error !== "cancel") {
      ElMessage.error("操作失败，请稍后重试");
    }
  }
};

onMounted(() => {
  fetchShopList();
  fetchGlobalHistory();
});
</script>

<style scoped lang="scss">
.shop-popularity-container {
  padding: 20px;
}

.stats-row {
  margin-bottom: 20px;
}

.stat-card {
  .stat-body {
    display: flex;
    align-items: center;
    gap: 16px;
  }

  .stat-icon {
    width: 56px;
    height: 56px;
    border-radius: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 28px;

    &--shops {
      background: #e8f4fd;
      color: #409eff;
    }

    &--configured {
      background: #e8f8e8;
      color: #67c23a;
    }

    &--base {
      background: #fdf6ec;
      color: #e6a23c;
    }

    &--popularity {
      background: #fde8ef;
      color: #f56c6c;
    }
  }

  .stat-content {
    flex: 1;
  }

  .stat-title {
    font-size: 14px;
    color: var(--el-text-color-secondary);
    margin-bottom: 6px;
  }

  .stat-value {
    font-size: 28px;
    font-weight: 700;
    color: var(--el-text-color-primary);
    line-height: 1.2;
  }
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.search-form {
  margin-bottom: 16px;
}

.avatar-name {
  display: flex;
  align-items: center;
  gap: 8px;

  .name {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}



.pagination-container {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}

.shop-adjust-actions {
  display: flex;
  gap: 12px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.shop-adjust-tip {
  margin-top: 8px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.record-delta {
  font-weight: 600;
}

.record-delta--positive {
  color: var(--el-color-success);
}

.record-delta--negative {
  color: var(--el-color-danger);
}
</style>

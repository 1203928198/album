<template>
  <div class="shop-list-page-size-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>店铺列表每页条数配置</span>
          <div class="header-actions">
            <el-button @click="fetchConfig" :loading="loading">刷新</el-button>
            <el-button type="primary" :loading="submitting" @click="handleSave">
              保存
            </el-button>
          </div>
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
          仅对店铺商品列表「风格4（列表式展示）」生效。首屏各显示 1 页数据；置顶区向右滚动到底、
          普通区向下滚动到底时，若数据不满则自动加载下一页。取值范围 1 ~ 100。
        </template>
      </el-alert>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="160px"
        v-loading="loading"
        class="page-size-form"
      >
        <el-form-item label="置顶区每页条数" prop="pinnedPageSize">
          <el-input-number
            v-model="form.pinnedPageSize"
            :min="SHOP_LIST_PAGE_SIZE_MIN"
            :max="SHOP_LIST_PAGE_SIZE_MAX"
            :step="1"
            :precision="0"
            style="width: 220px"
          />
          <div class="form-tip">置顶列表横向滚动，向右到底时加载下一页</div>
        </el-form-item>

        <el-form-item label="普通区每页条数" prop="normalPageSize">
          <el-input-number
            v-model="form.normalPageSize"
            :min="SHOP_LIST_PAGE_SIZE_MIN"
            :max="SHOP_LIST_PAGE_SIZE_MAX"
            :step="1"
            :precision="0"
            style="width: 220px"
          />
          <div class="form-tip">普通列表竖向滚动，向下到底时加载下一页</div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  SHOP_LIST_PAGE_SIZE_MAX,
  SHOP_LIST_PAGE_SIZE_MIN,
  getShopListPageSizeConfig,
  updateShopListPageSizeConfig,
} from "@/api";

const formRef = ref(null);
const loading = ref(false);
const submitting = ref(false);

const form = reactive({
  pinnedPageSize: SHOP_LIST_PAGE_SIZE_MIN,
  normalPageSize: SHOP_LIST_PAGE_SIZE_MIN,
});

const rules = {
  pinnedPageSize: [
    { required: true, message: "请输入置顶区每页条数", trigger: "blur" },
    {
      type: "number",
      min: SHOP_LIST_PAGE_SIZE_MIN,
      max: SHOP_LIST_PAGE_SIZE_MAX,
      message: `取值范围 ${SHOP_LIST_PAGE_SIZE_MIN} ~ ${SHOP_LIST_PAGE_SIZE_MAX}`,
      trigger: "blur",
    },
  ],
  normalPageSize: [
    { required: true, message: "请输入普通区每页条数", trigger: "blur" },
    {
      type: "number",
      min: SHOP_LIST_PAGE_SIZE_MIN,
      max: SHOP_LIST_PAGE_SIZE_MAX,
      message: `取值范围 ${SHOP_LIST_PAGE_SIZE_MIN} ~ ${SHOP_LIST_PAGE_SIZE_MAX}`,
      trigger: "blur",
    },
  ],
};

const fetchConfig = async () => {
  loading.value = true;
  try {
    const config = await getShopListPageSizeConfig();
    form.pinnedPageSize = config.pinnedPageSize;
    form.normalPageSize = config.normalPageSize;
  } catch (error) {
    ElMessage.error("获取配置失败");
  } finally {
    loading.value = false;
  }
};

const handleSave = async () => {
  if (!formRef.value) return;
  await formRef.value.validate(async (valid) => {
    if (!valid) return;
    try {
      submitting.value = true;
      const res = await updateShopListPageSizeConfig({
        pinnedPageSize: form.pinnedPageSize,
        normalPageSize: form.normalPageSize,
      });
      if (res?.data?.code === 200) {
        ElMessage.success("保存成功，C 端下次进店即生效");
        await fetchConfig();
      } else {
        ElMessage.error(res?.data?.message || "保存失败");
      }
    } catch (error) {
      ElMessage.error("保存失败，请稍后重试");
    } finally {
      submitting.value = false;
    }
  });
};

onMounted(() => {
  fetchConfig();
});
</script>

<style scoped lang="scss">
.shop-list-page-size-container {
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-actions {
  display: flex;
  gap: 12px;
}

.page-size-form {
  max-width: 640px;
}

.form-tip {
  margin-top: 8px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.6;
}
</style>

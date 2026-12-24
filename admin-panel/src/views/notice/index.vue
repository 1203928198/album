<template>
  <div class="notice-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>公告发布</span>
        </div>
      </template>

      <!-- 买家公告 / 卖家公告 两个列表 -->
      <el-tabs v-model="activeAudience" @tab-change="handleTabChange">
        <el-tab-pane label="买家公告" name="1">
          <notice-panel
            :audience="1"
            :refresh-tick="refreshTick"
            @changed="onAudienceChanged"
          />
        </el-tab-pane>
        <el-tab-pane label="卖家公告" name="2">
          <notice-panel
            :audience="2"
            :refresh-tick="refreshTick"
            @changed="onAudienceChanged"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from "vue";
import NoticePanel from "./components/NoticePanel.vue";

// 当前激活的公告对象：1=买家公告 2=卖家公告
const activeAudience = ref("1");
const refreshTick = ref(0);

const handleTabChange = () => {
  refreshTick.value += 1;
};

const onAudienceChanged = () => {
  refreshTick.value += 1;
};
</script>

<style lang="scss" scoped>
.notice-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }
}
</style>

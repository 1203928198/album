<template>
  <div class="user-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>用户管理</span>
<!--          <el-button type="primary" @click="handleAddUser">
            添加用户
          </el-button>-->
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="用户名/昵称/手机/邮箱"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="searchForm.shopName"
            placeholder="店铺名搜索"
            clearable
            style="width: 150px"
          />
        </el-form-item>
        <el-form-item>
          <el-select
            v-model="searchForm.status"
            style="width: 100px"
            placeholder="用户状态"
            clearable
          >
            <el-option label="正常" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="userList" style="width: 100%" v-loading="loading">
        <el-table-column label="头像" width="80">
          <template #default="scope">
            <el-avatar :size="40" :src="resolveAvatarSrc(scope.row)" @error="handleAvatarError">
              {{ getInitial(scope.row) }}
            </el-avatar>
          </template>
        </el-table-column>
        <el-table-column label="用户名" min-width="120" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.username || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="昵称" min-width="120" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.nickname || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="性别" width="80">
          <template #default="scope">
            <span>{{ formatGender(scope.row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="店铺名" min-width="160">
          <template #default="scope">
            <div v-if="scope.row.shopName" class="avatar-name">
              <el-avatar
                :size="24"
                :src="resolveShopLogoSrc(scope.row)"
                @error="handleAvatarError"
              >
                店
              </el-avatar>
              <span class="name" :title="scope.row.shopName">{{ scope.row.shopName }}</span>
            </div>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="手机号" width="120" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.phone || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="邮箱" min-width="160" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.email || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="微信绑定" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.openid ? 'success' : 'info'" size="small">
              {{ scope.row.openid ? '已绑定' : '未绑定' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="自营余额" width="110">
          <template #default="scope">
            <span>{{ formatFenAmount(scope.row.selfBalance) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="佣金余额" width="110">
          <template #default="scope">
            <span>{{ formatFenAmount(scope.row.commissionBalance) }}</span>
          </template>
        </el-table-column>
<!--        <el-table-column prop="agentGrade" label="代理商等级" width="100"/>-->
        <el-table-column prop="keyNum" label="卡密数量" />
        <el-table-column label="上级用户" width="130" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.superiorUserName || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="店铺基数" width="120">
          <template #default="scope">
            <span v-if="scope.row.popularityLoading">加载中...</span>
            <span v-else>{{ formatPopularityValue(scope.row.baseVisitCount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="当前人气" width="120">
          <template #default="scope">
            <span v-if="scope.row.popularityLoading">加载中...</span>
            <span v-else>{{ formatPopularityValue(scope.row.currentPopularity) }}</span>
          </template>
        </el-table-column>
        <!-- <el-table-column prop="userType" label="用户类型" width="120" /> -->
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="Number(scope.row.status) === 1 ? 'success' : 'danger'">
              <span>{{ scope.row.statusText || (Number(scope.row.status) === 1 ? '启用' : '禁用') }}</span>
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="170">
          <template #default="scope">
            <span>{{ scope.row.createTime || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="640" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="handleViewStatistics(scope.row)"
              >统计</el-button
            >
            <el-button type="primary" link @click="handleEdit(scope.row)"
              >编辑</el-button
            >
            <el-button
              type="success"
              link
              :disabled="!hasShop(scope.row)"
              @click="handleEditBaseVisitCount(scope.row)"
            >
              人气配置
            </el-button>
            <el-button type="danger" link @click="handleTZ(scope.row)">
              调整关系
            </el-button>
            <el-button
              type="warning"
              link
              @click="handleResetPassword(scope.row)"
              >修改密码</el-button
            >
            <el-button
              type="danger"
              link
              @click="handleStatusChange(scope.row)"
            >
              {{ scope.row.status==0 ? "启用" : "禁用" }}
            </el-button>
            <el-button type="danger" link @click="handleDelete(scope.row)">
              删除
            </el-button>
            <el-button type="warning" link @click="handleUnbindWechat(scope.row)">
              解绑微信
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

    <!-- 用户表单对话框 -->
    <el-dialog
      v-model="userDialogVisible"
      :title="isEdit ? '编辑用户' : '添加用户'"
      width="600px"
    >
      <el-form
        ref="userFormRef"
        :model="userForm"
        :rules="userRules"
        label-width="120px"
      >
<!--        <el-form-item label="头像">
          <div class="avatar-uploader-container">
            <el-avatar
              :size="100"
              :src="
                userForm.v
                  ? 'https://localhost:9999/api/files/'+userForm.avatarName
                  : default_avatar
              "
              @error="handleAvatarError"
            >
            </el-avatar>
            <el-upload
              class="avatar-uploader"
              :http-request="uploadAvatar"
              :show-file-list="false"
              :before-upload="beforeAvatarUpload"
            >
              <el-button type="primary" size="small">更换头像</el-button>
            </el-upload>
          </div>
        </el-form-item>-->
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="userForm.username"
            placeholder="请输入用户名"
            :disabled="isEdit"
          />
        </el-form-item>
        <el-form-item label="性别" prop="gender">
          <el-radio-group v-model="userForm.gender">
            <el-radio label="0">未知</el-radio>
            <el-radio label="1">男</el-radio>
            <el-radio label="2">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="userForm.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="userForm.email" placeholder="请输入邮箱" />
        </el-form-item>
<!--        <el-form-item label="用户类型" prop="userType">
          <el-select
            v-model="userForm.userType"
            placeholder="请选择用户类型"
            style="width: 100%"
          >
            <el-option label="普通用户" value="普通用户" />
            <el-option label="VIP用户" value="VIP用户" />
            <el-option label="企业用户" value="企业用户" />
          </el-select>
        </el-form-item>-->
<!--        <el-form-item label="代理等级" prop="agentGrade">
          <el-select
            v-model="userForm.agentGrade"
            placeholder="请选择代理等级"
            style="width: 100%"
          >
            <el-option label="普通用户" value="普通用户" />
            <el-option label="VIP用户" value="VIP用户" />
            <el-option label="企业用户" value="企业用户" />
          </el-select>
        </el-form-item>-->
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="userForm.status">
            <el-radio label="1">正常</el-radio>
            <el-radio label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="密码" prop="password" v-if="!isEdit">
          <el-input
            v-model="userForm.password"
            placeholder="请输入密码"
            type="password"
            show-password
          />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword" v-if="!isEdit">
          <el-input
            v-model="userForm.confirmPassword"
            placeholder="请再次输入密码"
            type="password"
            show-password
          />
        </el-form-item>
        <el-form-item label="地址" prop="address" v-if="userForm.isAdmin">
          <el-input
            v-model="userForm.address"
            placeholder="请输入地址"
            type="textarea"
            rows="3"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="userDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitUserForm">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 重置密码对话框 -->
    <el-dialog v-model="passwordDialogVisible" title="重置密码" width="500px">
      <el-form
        ref="passwordFormRef"
        :model="passwordForm"
        :rules="passwordRules"
        label-width="120px"
      >
        <el-form-item label="用户名">
          <span>{{ passwordForm.username }}</span>
        </el-form-item>
        <el-form-item label="旧密码" prop="password">
          <el-input
            v-model="passwordForm.oldPass"
            placeholder="请输入旧密码"
            type="password"
            show-password
          />
        </el-form-item>
        <el-form-item label="新密码" prop="password">
          <el-input
            v-model="passwordForm.newPass"
            placeholder="请输入新密码"
            type="password"
            show-password
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input
            v-model="passwordForm.confirmPassword"
            placeholder="请再次输入新密码"
            type="password"
            show-password
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="passwordDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitPasswordForm">确定</el-button>
        </span>
      </template>
    </el-dialog>


    <!-- 调整推荐关系对话框 -->
    <el-dialog v-model="tzDialogVisible" title="调整推荐关系" width="600px">
      <div v-loading="referralLoading">
        <!-- 用户信息 -->
        <el-descriptions title="用户信息" :column="2" border v-if="referralDetail.userId">
          <el-descriptions-item label="用户ID">{{ referralDetail.userId }}</el-descriptions-item>
          <el-descriptions-item label="昵称">{{ referralDetail.nickname || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ referralDetail.phone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="直推下级">{{ referralDetail.directCount || 0 }}人</el-descriptions-item>
          <el-descriptions-item label="累计佣金">¥{{ referralDetail.totalCommission || '0.00' }}</el-descriptions-item>
          <el-descriptions-item label="可提现佣金">¥{{ referralDetail.availableCommission || '0.00' }}</el-descriptions-item>
        </el-descriptions>

        <!-- 当前推荐人信息 -->
        <el-descriptions title="当前推荐人" :column="2" border style="margin-top: 20px;" v-if="referralDetail.userId">
          <el-descriptions-item label="推荐人ID">{{ referralDetail.referrerId || '无' }}</el-descriptions-item>
          <el-descriptions-item label="推荐人昵称">{{ referralDetail.referrerNickname || '-' }}</el-descriptions-item>
          <el-descriptions-item label="推荐人手机">{{ referralDetail.referrerPhone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="绑定时间">{{ referralDetail.bindTime || '-' }}</el-descriptions-item>
        </el-descriptions>

        <!-- 调整表单 -->
        <el-form
          ref="tzFormRef"
          :model="tzForm"
          label-width="120px"
          style="margin-top: 20px;"
        >
          <el-form-item label="选择新推荐人">
            <el-select
              v-model="tzForm.newReferrerId"
              filterable
              remote
              clearable
              reserve-keyword
              placeholder="请搜索用户（留空表示取消推荐关系）"
              :remote-method="remoteMethodList"
              :loading="loading"
              style="width: 100%;"
            >
              <el-option
                v-for="item in select_user_listo"
                :key="item.id"
                :label="`${item.username} (ID: ${item.id}${item.phone ? ', ' + item.phone : ''})`"
                :value="item.id"
              >
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-alert
              v-if="!tzForm.newReferrerId"
              title="留空将取消该用户的推荐关系"
              type="warning"
              :closable="false"
              show-icon
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="tzDialogVisible = false">取消</el-button>
          <el-button type="danger" @click="handleClearReferrer" v-if="referralDetail.referrerId">
            取消推荐关系
          </el-button>
          <el-button type="primary" @click="submitTzForm" :loading="tzSubmitting">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 编辑店铺人气基数对话框 -->
    <el-dialog
      v-model="baseVisitCountDialogVisible"
      title="编辑店铺人气基数"
      width="500px"
    >
      <el-form
        ref="baseVisitCountFormRef"
        :model="baseVisitCountForm"
        :rules="baseVisitCountRules"
        label-width="120px"
      >
        <el-form-item label="店铺">
          <span>{{ baseVisitCountForm.shopName || baseVisitCountForm.username || '-' }}</span>
        </el-form-item>
        <el-form-item label="店铺人气基数" prop="baseVisitCount">
          <el-input-number
            v-model="baseVisitCountForm.baseVisitCount"
            :min="0"
            :step="100"
            :precision="0"
            style="width: 100%"
            placeholder="请输入店铺人气基数"
          />
        </el-form-item>
        <el-form-item label="增减值">
          <el-input-number
            v-model="baseVisitCountForm.adjustDelta"
            :step="100"
            :precision="0"
            style="width: 100%"
            placeholder="支持 -1000 / +1000"
          />
          <div class="base-visit-adjust-actions">
            <el-button :loading="baseVisitCountSubmitting" @click="applyBaseVisitAdjustDelta">
              按增减值调整
            </el-button>
            <el-button :loading="baseVisitCountSubmitting" @click="applyBaseVisitAdjustAction('increase')">
              增加基数
            </el-button>
            <el-button :loading="baseVisitCountSubmitting" @click="applyBaseVisitAdjustAction('decrease')">
              减少基数
            </el-button>
          </div>
          <div class="base-visit-adjust-tip">
            支持直接输入负数/正数调整，也可以输入正数后点击“增加基数 / 减少基数”。
          </div>
        </el-form-item>
        <el-form-item label="当前人气">
          <span>{{ formatPopularityValue(baseVisitCountForm.currentPopularity) }}</span>
        </el-form-item>
      </el-form>
      <el-divider content-position="left">加减记录</el-divider>
      <el-table
        :data="baseVisitCountRecordList"
        v-loading="baseVisitCountRecordLoading"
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
          <el-button @click="baseVisitCountDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitBaseVisitCountForm" :loading="baseVisitCountSubmitting">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 全局店铺人气基数配置对话框 -->
    <el-dialog
      v-model="globalVisitConfigDialogVisible"
      title="全局店铺人气基数"
      width="500px"
    >
      <el-form
        ref="globalVisitConfigFormRef"
        :model="globalVisitConfigForm"
        :rules="globalVisitConfigRules"
        label-width="140px"
      >
        <el-form-item label="全局店铺基数" prop="globalVisitCount">
          <el-input-number
            v-model="globalVisitConfigForm.globalVisitCount"
            :min="0"
            :step="100"
            :precision="0"
            style="width: 100%"
            placeholder="请输入全局店铺人气基数"
          />
        </el-form-item>
        <el-form-item>
          <el-alert
            title="说明"
            type="info"
            :closable="false"
            show-icon
          >
            <template #default>
              配置后，所有没有单独设置店铺人气基数的店铺都会使用这个值。
            </template>
          </el-alert>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="globalVisitConfigDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitGlobalVisitConfigForm" :loading="globalVisitConfigSubmitting">确定</el-button>
        </span>
      </template>
    </el-dialog>


  <!-- 用户统计数据抽屉 -->
    <el-drawer
      v-model="statDrawerVisible"
      title="用户统计数据"
      size="560px"
      :destroy-on-close="false"
    >
      <div v-loading="statLoading" class="stat-drawer-body">
        <template v-if="statTarget">
          <el-descriptions :column="3" border size="small" class="stat-user-info">
            <el-descriptions-item label="用户ID">{{ statTarget.id }}</el-descriptions-item>
            <el-descriptions-item label="用户名">{{ statTarget.username || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ statTarget.phone || '-' }}</el-descriptions-item>
          </el-descriptions>

          <div class="stat-date-bar">
            <el-radio-group v-model="statDateRange" size="small" @change="fetchStatData">
              <el-radio-button v-for="t in statDateOptions" :key="t.value" :label="t.value">
                {{ t.label }}
              </el-radio-button>
            </el-radio-group>
          </div>

          <div v-if="commonStat" class="stat-section">
            <div class="stat-section-title">通用统计</div>
            <div class="stat-grid">
              <div class="stat-card">
                <div class="stat-label">粉丝数</div>
                <div class="stat-value">{{ fmtNum(commonStat.followersCount) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">关注数</div>
                <div class="stat-value">{{ fmtNum(commonStat.followingCount) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">动态数</div>
                <div class="stat-value">{{ fmtNum(commonStat.dynamicsCount) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">获赞数</div>
                <div class="stat-value">{{ fmtNum(commonStat.likesCount) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">商品数</div>
                <div class="stat-value">{{ fmtNum(commonStat.productsCount) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">访客数</div>
                <div class="stat-value">{{ fmtNum(commonStat.visitorsCount) }}</div>
              </div>
            </div>
          </div>

          <div v-if="sellerStat" class="stat-section">
            <div class="stat-section-title">卖家统计（{{ statDateRangeLabel }}）</div>
            <div class="stat-grid">
              <div class="stat-card stat-card-money">
                <div class="stat-label">销售额(元)</div>
                <div class="stat-value">{{ fmtMoney(sellerStat.salesAmount) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">成交订单</div>
                <div class="stat-value">{{ fmtNum(sellerStat.completedOrders) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">成交人数</div>
                <div class="stat-value">{{ fmtNum(sellerStat.dealPeople) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">客单价(元)</div>
                <div class="stat-value">{{ fmtMoney(sellerStat.avgPrice) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">新增粉丝</div>
                <div class="stat-value">{{ fmtNum(sellerStat.newFollowers) }}</div>
              </div>
              <div class="stat-card stat-card-money">
                <div class="stat-label">提现金额(元)</div>
                <div class="stat-value">{{ fmtMoney(sellerStat.withdrawAmount) }}</div>
              </div>
              <div class="stat-card stat-card-money">
                <div class="stat-label">已结算(元)</div>
                <div class="stat-value">{{ fmtMoney(sellerStat.settledAmount) }}</div>
              </div>
              <div class="stat-card stat-card-money">
                <div class="stat-label">待结算(元)</div>
                <div class="stat-value">{{ fmtMoney(sellerStat.pendingSettlement) }}</div>
              </div>
              <div class="stat-card">
                <div class="stat-label">访问次数</div>
                <div class="stat-value">{{ fmtNum(sellerStat.visits) }}</div>
              </div>
            </div>
          </div>
        </template>
      </div>
    </el-drawer>

  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick, toRaw } from "vue";
import {
  getAdminList,
  updateUser,
  setsuperior,
  deleteAdmin_v,
  upLoadAvatar,
  resetUser,
  getUserList,
  authCode,
  addUser,
  updateUserStatus,
  deleteUser,
  getUserReferralDetail,
  adjustUserReferrer,
  adjustUserBaseVisitCount,
  getUserBaseVisitCount,
  setUserBaseVisitCount,
  getSystemConfigByKey,
  addSystemConfig,
  updateSystemConfig,
  getAdminUserStat,
  getAdminUserSellerStat,
} from "@/api";
import axios from '@/utils/request'; // 假设这是你的axios配置文件路径
import { ElMessage, ElMessageBox } from "element-plus";
import default_avatar from "@/assets/默认头像.svg";
import { useStore } from "vuex";

const store = useStore();
// 查询表单
const searchForm = reactive({
  keyword: "",
  shopName: "",
  status: ""
});

// 全局人气基数配置
const globalVisitConfigDialogVisible = ref(false);
const globalVisitConfigFormRef = ref(null);
const globalVisitConfigSubmitting = ref(false);
const globalVisitConfigForm = reactive({
  globalVisitCount: 0
});
const globalVisitConfigRules = {
  globalVisitCount: [
    {
      required: true,
      message: "请输入全局店铺人气基数",
      trigger: "blur",
    },
    {
      type: "number",
      min: 0,
      message: "人气基数不能为负数",
      trigger: "blur",
    },
  ],
};

const handleGlobalVisitConfig = async () => {
  globalVisitConfigDialogVisible.value = true;
  try {
    const res = await getSystemConfigByKey("global_default_visit_count");
    const ok = res?.data?.code === 200 && typeof res.data.data === "string";
    if (ok) {
      const parsed = parseInt(res.data.data.trim(), 10);
      globalVisitConfigForm.globalVisitCount = Number.isNaN(parsed) ? 0 : parsed;
    } else {
      globalVisitConfigForm.globalVisitCount = 0;
    }
  } catch {
    globalVisitConfigForm.globalVisitCount = 0;
  }
};

const submitGlobalVisitConfigForm = async () => {
  if (!globalVisitConfigFormRef.value) return;
  await globalVisitConfigFormRef.value.validate(async (valid) => {
    if (!valid) return;
    try {
      globalVisitConfigSubmitting.value = true;
      const payload = [
        {
          configKey: "global_default_visit_count",
          configValue: String(globalVisitConfigForm.globalVisitCount),
        },
      ];
      const res = await addSystemConfig(payload);
      if (res?.data?.code === 200) {
        ElMessage.success("全局店铺人气基数已更新");
        globalVisitConfigDialogVisible.value = false;
      } else {
        ElMessage.error(res?.data?.message || "保存失败");
      }
    } catch (e) {
      ElMessage.error("保存失败，请稍后重试");
    } finally {
      globalVisitConfigSubmitting.value = false;
    }
  });
};

// 分页参数
const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);
const userList = ref([]);
const select_user_listo = ref([]);
const baseVisitCountRecordLoading = ref(false);
const baseVisitCountRecordList = ref([]);
// 用户表单对话框
const userDialogVisible = ref(false);
const userFormRef = ref(null);
const isEdit = ref(false);
const userForm = reactive({});

//调整关系
const tzDialogVisible= ref(false);
const tzSubmitting = ref(false);
const referralLoading = ref(false);
const tzFormRef = ref(null);
let tzForm = reactive({
  userId: 0,
  newReferrerId: null,
});
// 推荐关系详情
const referralDetail = reactive({
  userId: null,
  nickname: '',
  phone: '',
  referrerId: null,
  referrerNickname: '',
  referrerPhone: '',
  directCount: 0,
  totalCommission: '0.00',
  availableCommission: '0.00',
  bindTime: '',
  referralPath: '',
});

// 重置密码对话框
const passwordDialogVisible = ref(false);
const passwordFormRef = ref(null);
const passwordForm = reactive({
  id: "",
  username: "",
  newPass: "",
  oldPass: "",
  confirmPassword: "",
});




// 用户表单验证规则
const userRules = {
  username: [
    {
      required: true,
      message: "请输入用户名",
      trigger: "blur",
    },
    {
      min: 3,
      max: 20,
      message: "长度在 3 到 20 个字符",
      trigger: "blur",
    },
  ],
  phone: [
    {
      required: true,
      message: "请输入手机号",
      trigger: "blur",
    },
    {
      pattern: /^1[3-9]\d{9}$/,
      message: "请输入正确的手机号码",
      trigger: "blur",
    },
  ],
  email: [
    {
      required: true,
      message: "请输入邮箱",
      trigger: "blur",
    },
    {
      type: "email",
      message: "请输入正确的邮箱地址",
      trigger: "blur",
    },
  ],
  password: [
    {
      required: true,
      message: "请输入密码",
      trigger: "blur",
    },
    {
      min: 6,
      message: "密码长度不能少于6个字符",
      trigger: "blur",
    },
  ],
  confirmPassword: [
    {
      required: true,
      message: "请再次输入密码",
      trigger: "blur",
    },
    {
      validator: (rule, value, callback) => {
        if (value !== userForm.value.password) {
          callback(new Error("两次输入密码不一致"));
        } else {
          callback();
        }
      },
      trigger: "blur",
    },
  ],
};

// 密码表单验证规则
const passwordRules = {
  oldPass: [
    {
      required: true,
      message: "请输入旧密码",
      trigger: "blur",
    },
    {
      min: 6,
      message: "密码长度不能少于6个字符",
      trigger: "blur",
    },
  ],
  newPass: [
    {
      required: true,
      message: "请输入新密码",
      trigger: "blur",
    },
    {
      min: 6,
      message: "密码长度不能少于6个字符",
      trigger: "blur",
    },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.oldPass) {
          callback(new Error("两次输入密码一致"));
        } else {
          callback();
        }
      },
      trigger: "blur",
    },
  ],
  confirmPassword: [
    {
      required: true,
      message: "请再次输入新密码",
      trigger: "blur",
    },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.newPass) {
          callback(new Error("两次输入密码不一致"));
        } else {
          callback();
        }
      },
      trigger: "blur",
    },
  ],
};

// ======================== 人气基数相关 ========================

// 编辑人气基数对话框
const baseVisitCountDialogVisible = ref(false);
const baseVisitCountFormRef = ref(null);
const baseVisitCountSubmitting = ref(false);
const baseVisitCountForm = reactive({
  userId: null,
  username: '',
  shopName: '',
  baseVisitCount: 0,
  currentPopularity: null,
  adjustDelta: 0,
});

// 人气基数表单验证规则
const baseVisitCountRules = {
  baseVisitCount: [
    {
      required: true,
      message: "请输入店铺人气基数",
      trigger: "blur",
    },
    {
      type: "number",
      min: 0,
      message: "人气基数不能为负数",
      trigger: "blur",
    },
  ],
};
const toOptionalNumber = (value) => {
  if (value === null || value === undefined || value === '') return null;
  const parsed = Number(value);
  return Number.isNaN(parsed) ? null : parsed;
};

const pickValueByKeys = (source, keys) => {
  if (!source || typeof source !== 'object') return null;
  for (const key of keys) {
    if (source[key] !== null && source[key] !== undefined && source[key] !== '') {
      return source[key];
    }
  }
  return null;
};

const hasShop = (row = {}) => Boolean(row.shopName);

const getRowCurrentPopularity = (row = {}) =>
  toOptionalNumber(
    pickValueByKeys(row, [
      'currentPopularity',
      'currentVisitCount',
      'shopVisitCount',
      'visitCount',
      'displayVisitCount',
      'finalVisitCount',
      'totalVisitCount',
      'popularity'
    ])
  );

const normalizeRecordList = (payload) => {
  if (!payload || typeof payload !== 'object') return [];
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
    payload.data?.list
  ];
  for (const candidate of candidates) {
    if (Array.isArray(candidate)) {
      return candidate;
    }
  }
  return [];
};

const normalizePopularityDetail = (payload, row = {}) => {
  if (typeof payload === 'number' || typeof payload === 'string') {
    return {
      baseVisitCount: toOptionalNumber(payload),
      currentPopularity: getRowCurrentPopularity(row),
      records: []
    };
  }

  if (!payload || typeof payload !== 'object') {
    return {
      baseVisitCount: null,
      currentPopularity: getRowCurrentPopularity(row),
      records: []
    };
  }

  return {
    baseVisitCount: toOptionalNumber(
      pickValueByKeys(payload, ['baseVisitCount', 'visitBaseCount', 'baseCount', 'shopBaseVisitCount'])
    ),
    currentPopularity:
      toOptionalNumber(
        pickValueByKeys(payload, [
          'currentPopularity',
          'currentVisitCount',
          'shopVisitCount',
          'visitCount',
          'displayVisitCount',
          'finalVisitCount',
          'totalVisitCount',
          'popularity'
        ])
      ) ?? getRowCurrentPopularity(row),
    records: normalizeRecordList(payload)
  };
};

const formatPopularityValue = (value) => {
  const parsed = toOptionalNumber(value);
  return parsed === null ? '-' : parsed;
};

// ======================== 列表字段展示辅助 ========================

// 兼容后端分页容器（PageResult: items/total，兼容 records/list）
const getListItems = (payload) => {
  if (!payload || typeof payload !== 'object') return [];
  if (Array.isArray(payload.items)) return payload.items;
  if (Array.isArray(payload.records)) return payload.records;
  if (Array.isArray(payload.list)) return payload.list;
  return [];
};

const getListTotal = (payload) => {
  const num = Number(payload?.total);
  return Number.isFinite(num) ? num : 0;
};

// 后端 avatarUrl/shopLogo 已是可访问地址（本地文件/COS/OOS 已由后端 resolveAccessUrl 解析）
// 对仍为相对路径的情况兼容拼接基础域名，不再拼 /files 前缀
const normalizeImageUrl = (url) => {
  if (!url) return '';
  const trimmed = String(url).trim();
  if (!trimmed) return '';
  if (/^(https?:)?\/\//i.test(trimmed)) return trimmed;
  const base = (axios.defaults.baseURL || '').replace(/\/+$/, '');
  return base + (trimmed.startsWith('/') ? trimmed : '/' + trimmed);
};

const resolveAvatarSrc = (row = {}) => normalizeImageUrl(row.avatarUrl) || default_avatar;

const resolveShopLogoSrc = (row = {}) => normalizeImageUrl(row.shopLogo);

const getInitial = (row = {}) => {
  const name = row.nickname || row.username || '';
  return name ? name.charAt(0).toUpperCase() : 'U';
};

const formatGender = (row = {}) => {
  if (row.genderText) return row.genderText;
  if (row.gender === 1) return '男';
  if (row.gender === 2) return '女';
  return '未知';
};

// 后端余额单位为分（balanceCent），转换为元展示
const formatFenAmount = (value) => {
  const num = Number(value);
  if (!Number.isFinite(num)) return '-';
  return '¥' + (num / 100).toFixed(2);
};

const formatRecordDelta = (record = {}) => {
  const delta = toOptionalNumber(
    pickValueByKeys(record, ['delta', 'adjustDelta', 'changeValue', 'changeAmount', 'amount'])
  );
  if (delta === null) return '-';
  return delta > 0 ? `+${delta}` : `${delta}`;
};

const getRecordDeltaClass = (record = {}) => {
  const delta = toOptionalNumber(
    pickValueByKeys(record, ['delta', 'adjustDelta', 'changeValue', 'changeAmount', 'amount'])
  );
  if (delta === null || delta === 0) return '';
  return delta > 0 ? 'record-delta--positive' : 'record-delta--negative';
};

const getRecordBeforeValue = (record = {}) =>
  pickValueByKeys(record, ['beforeValue', 'beforeCount', 'oldValue', 'previousValue', 'beforeBaseVisitCount']);

const getRecordAfterValue = (record = {}) =>
  pickValueByKeys(record, ['afterValue', 'afterCount', 'newValue', 'currentValue', 'afterBaseVisitCount']);

const getRecordOperator = (record = {}) =>
  pickValueByKeys(record, ['operatorName', 'operator', 'createBy', 'creatorName', 'updatedBy']) || '-';

const getRecordRemark = (record = {}) =>
  pickValueByKeys(record, ['remark', 'reason', 'description', 'note']) || '-';

const formatRecordTime = (record = {}) =>
  pickValueByKeys(record, ['createTime', 'createdAt', 'operateTime', 'operationTime', 'updateTime']) || '-';

const fetchUserPopularityDetail = async (userId, row) => {
  const res = await getUserBaseVisitCount(userId);
  if (res?.data?.code === 200) {
    return normalizePopularityDetail(res.data.data, row);
  }
  return normalizePopularityDetail(null, row);
};

const hydrateUserPopularityDetails = async (rows) => {
  await Promise.all(
    rows.map(async (row) => {
      row.popularityLoading = !!hasShop(row);
      if (!hasShop(row)) {
        row.baseVisitCount = null;
        row.currentPopularity = getRowCurrentPopularity(row);
        row.popularityLoading = false;
        return;
      }
      try {
        const detail = await fetchUserPopularityDetail(row.id, row);
        row.baseVisitCount = detail.baseVisitCount;
        row.currentPopularity = detail.currentPopularity;
      } catch (error) {
        row.baseVisitCount = null;
        row.currentPopularity = getRowCurrentPopularity(row);
      } finally {
        row.popularityLoading = false;
      }
    })
  );
};

const refreshUserPopularityDetail = async (row) => {
  if (!row || !hasShop(row)) return;
  row.popularityLoading = true;
  try {
    const detail = await fetchUserPopularityDetail(row.id, row);
    row.baseVisitCount = detail.baseVisitCount;
    row.currentPopularity = detail.currentPopularity;
  } catch (error) {
    row.baseVisitCount = null;
    row.currentPopularity = getRowCurrentPopularity(row);
  } finally {
    row.popularityLoading = false;
  }
};

//搜索获取用户的列表
const remoteMethodList = async (query) => {
  if (!query) {
    select_user_listo.value = [];
    return;
  }
  const params = {
    page: 1,
    size: 20,       // 增加搜索结果数量
    keyword: query,
    status: 1,      // 只搜索启用的用户，避免选择禁用用户作为推荐人
  };
  const res = await getUserList(params);
  if (res.data && res.data.code === 200) {
    if (res.data.data) {
      // 排除当前正在编辑的用户
      const items = getListItems(res.data.data);
      select_user_listo.value = items.filter(item => item.id !== tzForm.userId);
    }
  }
};
// 获取用户列表
const fetchUserList = async () => {
  loading.value = true;
  try {
    const params = {
      page: currentPage.value,
      size: pageSize.value,
      keyword: searchForm.keyword,
      shopName: searchForm.shopName,
      status: searchForm.status
    };

    const res = await getUserList(params);

    if (res.data && res.data.code === 200) {
      // 兼容后端分页容器（PageResult.items/total，兼容 records）
      if (res.data.data) {
        const items = getListItems(res.data.data);
        userList.value = items.map((item) => ({
          ...item,
          baseVisitCount: null,
          currentPopularity: getRowCurrentPopularity(item),
          popularityLoading: hasShop(item)
        }));

        total.value = getListTotal(res.data.data);

        await hydrateUserPopularityDetails(userList.value);
      } else {
        userList.value = [];
        total.value = 0;
      }
    } else {
      ElMessage.error(res.data?.message || res.message || '获取用户列表失败');
      userList.value = [];
      total.value = 0;
    }
  } catch (error) {
    console.error('获取用户列表失败', error);
    ElMessage.error('获取用户列表失败，请稍后再试');
    userList.value = [];
    total.value = 0;
  } finally {
    loading.value = false;
  }
};

// 搜索
const handleSearch = () => {
  currentPage.value = 1;
  fetchUserList();
};

// 重置搜索
const resetSearch = () => {
  searchForm.keyword = "";
  searchForm.shopName = "";
  searchForm.status = "";
  currentPage.value = 1;
  fetchUserList();
};

// 页码变化
const handleCurrentChange = (newPage) => {
  currentPage.value = newPage;
  fetchUserList();
};

// 每页条数变化
const handleSizeChange = (newSize) => {
  pageSize.value = newSize;
  currentPage.value = 1;
  fetchUserList();
};

// 添加用户
const handleAddUser = () => {
  isEdit.value = false;
  // 重置表单
  Object.keys(userForm).forEach((key) => {
    delete userForm[key];
  });
  
  // 设置默认值
  userForm.gender = "男";
  userForm.userType = "普通用户";
  userForm.status = 1; // 使用数值1表示"启用"状态(0=禁用,1=启用)
  userDialogVisible.value = true;
  // 在下一个事件循环重置表单验证状态
  setTimeout(() => {
    userFormRef.value?.resetFields();
  }, 0);
};
// 打开调整推荐关系对话框
const handleTZ = async (row) => {
  tzDialogVisible.value = true;
  tzForm.userId = row.id;
  tzForm.newReferrerId = null;
  select_user_listo.value = [];

  // 重置推荐关系详情
  Object.keys(referralDetail).forEach(key => {
    referralDetail[key] = key === 'directCount' ? 0 : (key === 'totalCommission' || key === 'availableCommission' ? '0.00' : (key === 'userId' || key === 'referrerId' ? null : ''));
  });

  // 获取推荐关系详情
  referralLoading.value = true;
  try {
    const res = await getUserReferralDetail(row.id);
    if (res.data && res.data.code === 200 && res.data.data) {
      const data = res.data.data;
      referralDetail.userId = data.userId;
      referralDetail.nickname = data.nickname;
      referralDetail.phone = data.phone;
      referralDetail.referrerId = data.referrerId;
      referralDetail.referrerNickname = data.referrerNickname;
      referralDetail.referrerPhone = data.referrerPhone;
      referralDetail.directCount = data.directCount || 0;
      referralDetail.totalCommission = data.totalCommission || '0.00';
      referralDetail.availableCommission = data.availableCommission || '0.00';
      referralDetail.bindTime = data.bindTime;
      referralDetail.referralPath = data.referralPath;
    } else {
      // 如果获取失败，使用行数据的基本信息
      referralDetail.userId = row.id;
      referralDetail.nickname = row.username;
      referralDetail.phone = row.phone;
    }
  } catch (error) {
    console.error('获取推荐关系详情失败', error);
    // 使用行数据的基本信息
    referralDetail.userId = row.id;
    referralDetail.nickname = row.username;
    referralDetail.phone = row.phone;
  } finally {
    referralLoading.value = false;
  }
};
// 编辑用户
const handleEdit = (row) => {
  isEdit.value = true;

  // 清空并填充表单数据
  Object.keys(userForm).forEach(key => {
    delete userForm[key];
  });

  // 深拷贝，避免直接修改原数据
  const parsedRow = JSON.parse(JSON.stringify(row));
  Object.assign(userForm, parsedRow);

  // 显式地复制phone和email字段，确保它们能被正确赋值
  if (row.phone !== undefined) {
    userForm.phone = row.phone;
  }

  if (row.email !== undefined) {
    userForm.email = row.email;
  }

  // 处理性别字段：将数字类型转换为字符串
  if (userForm.gender === 1) {
    userForm.gender = '1';
  } else if (userForm.gender === 2) {
    userForm.gender = '2';
  } else if (userForm.gender === 0) {
    userForm.gender = '0';
  }
  
  // 确保状态字段是正确的数值类型(1=启用,0=禁用)
  if (typeof userForm.status === 'string') {
    userForm.status = parseInt(userForm.status);
  }
  // 确保status字段有默认值
  if (userForm.status !== 0 && userForm.status !== 1) {
    userForm.status = 1; // 默认启用
  }

  // 确保在对话框展示前数据已经设置完成
  nextTick(() => {
    userDialogVisible.value = true;
    // 延迟一下再清除验证状态
    setTimeout(() => {
      // 只清除验证状态，不重置值
      userFormRef.value?.clearValidate();
    }, 100);
  });
};

// 删除用户
const handleDelete = (row) => {
  ElMessageBox.confirm(
    `确定要删除用户 ${row.username} 吗？删除后该用户可以再次使用微信注册。`,
    "提示",
    {
      confirmButtonText: "确定",
      cancelButtonText: "取消",
      type: "warning",
    }
  )
    .then(async () => {
      try {
        const res = await deleteUser(row.id);
        if (res && res.data && res.data.code === 200) {
          ElMessage.success("删除成功");
          // 重新加载列表
          fetchUserList();
        } else {
          ElMessage.error(res.data?.message || "删除失败");
        }
      } catch (error) {
        console.error("删除用户失败", error);
        ElMessage.error("删除用户失败，请稍后重试");
      }
    })
    .catch(() => {
      // 用户取消删除操作
    });
};

// 解绑微信
const handleUnbindWechat = async (row) => {
  // 先查询绑定状态
  try {
    const infoRes = await axios.get(`/admin/user/${row.id}/wechatInfo`)
    const info = infoRes.data?.data
    if (!info || !info.bound) {
      ElMessage.warning('该用户未绑定微信')
      return
    }

    await ElMessageBox.confirm(
      `确定解绑用户 "${row.username}" 的微信吗？\nOpenID: ${info.openid}\n解绑后用户将无法使用微信零钱提现。`,
      '解绑微信确认',
      { confirmButtonText: '确定解绑', cancelButtonText: '取消', type: 'warning' }
    )

    const res = await axios.post(`/admin/user/${row.id}/unbindWechat`)
    if (res.data?.code === 200) {
      ElMessage.success('解绑成功')
      fetchUserList()
    } else {
      ElMessage.error(res.data?.message || '解绑失败')
    }
  } catch (e) {
    if (e !== 'cancel') {
      console.error('解绑微信失败:', e)
      ElMessage.error('操作失败')
    }
  }
}

// 状态变更 - 禁用/启用
const handleStatusChange = (row) => {
  // 确保状态是数字类型
  const currentStatus = typeof row.status === 'string' ? parseInt(row.status) : row.status;
  const newStatus = currentStatus === 1 ? 0 : 1;
  const actionText = newStatus === 1 ? "启用" : "禁用";

  ElMessageBox.confirm(`确定要${actionText}用户 ${row.username} 吗？`, "提示", {
    confirmButtonText: "确定",
    cancelButtonText: "取消",
    type: "warning",
  })
    .then(async () => {
      try {
        // 调用专门的状态更新接口
        const res = await updateUserStatus({
          userId: row.id,
          status: newStatus,
          reason: `管理员${actionText}用户`
        });

        if (res && res.data && res.data.code === 200) {
          // 更新本地数据
          row.status = newStatus;
          ElMessage.success(`${actionText}成功`);
          // 重新加载列表以确保数据同步
          fetchUserList();
        } else {
          ElMessage.error(res.data?.message || `${actionText}失败`);
        }
      } catch (error) {
        console.error("更新用户状态失败", error);
        ElMessage.error(`${actionText}失败，请稍后重试`);
      }
    })
    .catch(() => {
      // 用户取消操作
    });
};

// 重置密码
const handleResetPassword = (row) => {
  passwordForm.id = row.id;
  passwordForm.username = row.username;
  passwordForm.password = "";
  passwordForm.confirmPassword = "";
  passwordDialogVisible.value = true;

  // upDatePassWord({
  // 	old
  // })
  // 在下一个事件循环重置表单验证状态
  setTimeout(() => {
    passwordFormRef.value?.resetFields();
  }, 0);
};
//提交调整推荐关系
const submitTzForm = async () => {
  // 如果选择的新推荐人就是自己，不允许
  if (tzForm.newReferrerId === tzForm.userId) {
    ElMessage.warning('不能将用户自己设为推荐人');
    return;
  }

  // 如果新推荐人和当前推荐人相同，无需操作
  if (tzForm.newReferrerId === referralDetail.referrerId) {
    ElMessage.info('推荐人未发生变化');
    tzDialogVisible.value = false;
    return;
  }

  tzSubmitting.value = true;
  try {
    const res = await adjustUserReferrer({
      userId: tzForm.userId,
      newReferrerId: tzForm.newReferrerId || null
    });

    if (res.data && res.data.code === 200) {
      ElMessage.success(tzForm.newReferrerId ? '推荐关系调整成功' : '已取消推荐关系');
      tzDialogVisible.value = false;
      fetchUserList();
    } else {
      ElMessage.error(res.data?.message || '调整失败');
    }
  } catch (error) {
    console.error('调整推荐关系失败', error);
    ElMessage.error('调整失败，请稍后重试');
  } finally {
    tzSubmitting.value = false;
  }
};

// 取消推荐关系
const handleClearReferrer = () => {
  ElMessageBox.confirm(
    `确定要取消用户 ${referralDetail.nickname || referralDetail.userId} 与推荐人的绑定关系吗？`,
    '取消推荐关系',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    }
  ).then(async () => {
    tzForm.newReferrerId = null;
    await submitTzForm();
  }).catch(() => {
    // 用户取消操作
  });
};
// 提交用户表单
const submitUserForm = async () => {
  if (!userFormRef.value) return;

  await userFormRef.value.validate(async (valid, fields) => {
    if (valid) {
      try {
        // 在实际应用中，这里应该调用API保存用户数据
        if (isEdit.value) {
          // 编辑用户
          try {
            const res = await updateUser(userForm);

            // 检查响应是否成功
            if (res && res.data && res.data.code === 200) {
              ElMessage.success('用户更新成功');
            } else {
              ElMessage.error('用户更新失败: ' + (res.data?.message || '未知错误'));
            }
            
            // 重新获取用户列表，刷新数据
            fetchUserList();
          } catch (error) {
            console.error('更新用户时发生错误:', error);
            ElMessage.error('用户更新失败，请稍后重试');
          }
        } else {
          // 模拟添加用户
          /*const newUser = {
            ...userForm,
            id: Date.now().toString(),
            createTime: new Date().toLocaleString(),
          };
          userList.value.unshift(newUser);
          total.value++;
          ElMessage.success("用户添加成功");*/
          // 编辑用户
          try {
            const res = await addUser(userForm);

            // 检查响应是否成功
            if (res && res.data && res.data.code === 200) {
              ElMessage.success('用户更新成功');
            } else {
              ElMessage.error('用户更新失败: ' + (res.data?.message || '未知错误'));
            }

            // 重新获取用户列表，刷新数据
            fetchUserList();
          } catch (error) {
            console.error('更新用户时发生错误:', error);
            ElMessage.error('用户更新失败，请稍后重试');
          }
        }

        userDialogVisible.value = false;
      } catch (error) {
        console.error("保存用户失败", error);
        ElMessage.error("保存用户失败");
      }
    }
  });
};

// 提交重置密码表单
const submitPasswordForm = async () => {
  if (!passwordFormRef.value) return;

  await passwordFormRef.value.validate(async (valid, fields) => {
    if (valid) {
      try {
        // 在实际应用中，这里应该调用API重置用户密码
        resetUser({
          id: passwordForm.id,
          oldPass: passwordForm.oldPass,
          newPass: passwordForm.newPass,
        }).then((res) => {
          if(res && res.data && res.data.code === 200) {
            ElMessage.success(res.data.message)
            passwordDialogVisible.value = false
          } else {
            ElMessage.error(res.data.message);
          }
        });
        // ElMessage.success('密码重置成功')
        // passwordDialogVisible.value = false
      } catch (error) {
        console.error("重置密码失败", error);
        ElMessage.error("重置密码失败");
      }
    }
  });
};

// 处理头像加载失败
const handleAvatarError = () => {
  // 静默失败，使用用户名首字母作为备用显示
};

// 上传头像前的验证
const beforeAvatarUpload = (file) => {
  const isImage = file.type.startsWith("image/");
  const isLt2M = file.size / 1024 / 1024 < 2;

  if (!isImage) {
    ElMessage.error("头像必须是图片格式!");
    return false;
  }
  if (!isLt2M) {
    ElMessage.error("头像大小不能超过 2MB!");
    return false;
  }
  return true;
};

// 上传头像
const uploadAvatar = async (options) => {
  try {
    const formData = new FormData();
    formData.append("file", options.file);
    formData.append("fileType", "images/avatar");

    const res = await upLoadAvatar(formData);
    if (res.status === 200) {
      userForm.value.avatarName = res.data.avatar;
      ElMessage.success("头像上传成功");
      fetchUserList();
    } else {
      ElMessage.error(res.message || "头像上传失败");
    }
  } catch (error) {
    console.error("头像上传失败", error);
    ElMessage.error("头像上传失败");
  }
};

// ======================== 店铺人气基数相关处理函数 ========================

// 打开编辑店铺人气基数对话框
const handleEditBaseVisitCount = async (row) => {
  if (!row.shopName) {
    ElMessage.warning('该用户暂无店铺');
    return;
  }
  baseVisitCountForm.userId = row.id;
  baseVisitCountForm.username = row.username;
  baseVisitCountForm.shopName = row.shopName;
  baseVisitCountForm.baseVisitCount = row.baseVisitCount ?? 0;
  baseVisitCountForm.currentPopularity = row.currentPopularity;
  baseVisitCountForm.adjustDelta = 0;
  baseVisitCountDialogVisible.value = true;

  // 先获取当前店铺人气基数
  baseVisitCountRecordLoading.value = true;
  try {
    const detail = await fetchUserPopularityDetail(row.id, row);
    baseVisitCountForm.baseVisitCount = detail.baseVisitCount ?? 0;
    baseVisitCountForm.currentPopularity = detail.currentPopularity;
    baseVisitCountRecordList.value = detail.records;
  } catch (error) {
    console.error('获取店铺人气基数失败:', error);
    baseVisitCountRecordList.value = [];
  } finally {
    baseVisitCountRecordLoading.value = false;
  }
};

// 提交店铺人气基数表单
const submitBaseVisitCountForm = async () => {
  if (Number(baseVisitCountForm.adjustDelta) !== 0) {
    await applyBaseVisitAdjustDelta();
    if (!baseVisitCountSubmitting.value) {
      baseVisitCountDialogVisible.value = false;
      baseVisitCountForm.adjustDelta = 0;
    }
    return;
  }
  if (!baseVisitCountFormRef.value) return;

  await baseVisitCountFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        baseVisitCountSubmitting.value = true;
        const res = await setUserBaseVisitCount(
          baseVisitCountForm.userId,
          baseVisitCountForm.baseVisitCount
        );

        if (res.data && res.data.code === 200) {
          syncUserRowBaseVisitCount(baseVisitCountForm.userId, baseVisitCountForm.baseVisitCount);
          const row = userList.value.find((item) => item.id === baseVisitCountForm.userId);
          if (row) {
            await refreshUserPopularityDetail(row);
            baseVisitCountForm.currentPopularity = row.currentPopularity;
            const detail = await fetchUserPopularityDetail(row.id, row);
            baseVisitCountRecordList.value = detail.records;
          }
          ElMessage.success('店铺人气基数设置成功');
          baseVisitCountDialogVisible.value = false;
          baseVisitCountForm.adjustDelta = 0;
        } else {
          ElMessage.error('店铺人气基数设置失败: ' + (res.data?.message || '未知错误'));
        }
      } catch (error) {
        console.error('设置店铺人气基数失败:', error);
        ElMessage.error('店铺人气基数设置失败，请稍后重试');
      } finally {
        baseVisitCountSubmitting.value = false;
      }
    }
  });
};

const syncUserRowBaseVisitCount = (userId, value) => {
  const row = userList.value.find((item) => item.id === userId);
  if (row) {
    row.baseVisitCount = value;
  }
};

const submitBaseVisitAdjustDelta = async (delta) => {
  try {
    baseVisitCountSubmitting.value = true;
    const res = await adjustUserBaseVisitCount(baseVisitCountForm.userId, delta);
    if (res?.data?.code === 200) {
      const detail = normalizePopularityDetail(res.data.data, {
        currentPopularity: baseVisitCountForm.currentPopularity
      });
      const nextValue = detail.baseVisitCount ?? 0;
      baseVisitCountForm.baseVisitCount = nextValue;
      baseVisitCountForm.currentPopularity = detail.currentPopularity;
      syncUserRowBaseVisitCount(baseVisitCountForm.userId, nextValue);
      const row = userList.value.find((item) => item.id === baseVisitCountForm.userId);
      if (row) {
        row.currentPopularity = detail.currentPopularity;
        const latestDetail = await fetchUserPopularityDetail(row.id, row);
        baseVisitCountRecordList.value = latestDetail.records;
      }
      ElMessage.success(`店铺人气基数已调整为 ${nextValue}`);
      baseVisitCountForm.adjustDelta = 0;
    } else {
      ElMessage.error('店铺人气基数调整失败: ' + (res.data?.message || '未知错误'));
    }
  } catch (error) {
    console.error('调整店铺人气基数失败:', error);
    ElMessage.error('店铺人气基数调整失败，请稍后重试');
  } finally {
    baseVisitCountSubmitting.value = false;
  }
};

const applyBaseVisitAdjustDelta = async () => {
  const delta = Number(baseVisitCountForm.adjustDelta) || 0;
  if (delta === 0) {
    ElMessage.warning('请输入非 0 的增减值');
    return;
  }
  await submitBaseVisitAdjustDelta(delta);
};

const applyBaseVisitAdjustAction = async (action) => {
  const step = Math.abs(Number(baseVisitCountForm.adjustDelta) || 0);
  if (step === 0) {
    ElMessage.warning('请输入正数后再执行增加/减少');
    return;
  }
  await submitBaseVisitAdjustDelta(action === 'decrease' ? -step : step);
};

onMounted(() => {
  fetchUserList();
});

// ======================== 用户统计抽屉 ========================
const statDrawerVisible = ref(false);
const statLoading = ref(false);
const statTarget = ref(null);
const statDateRange = ref('today');
const statDateOptions = [
  { value: 'today', label: '今日' },
  { value: 'yesterday', label: '昨日' },
  { value: 'week', label: '近7天' },
  { value: 'month', label: '近30天' }
];
const statDateRangeLabel = ref('今日');
const commonStat = ref(null);
const sellerStat = ref(null);

const fmtNum = (value) => {
  const num = Number(value);
  if (value === undefined || value === null || value === '' || Number.isNaN(num)) return '0';
  return num.toLocaleString('zh-CN');
};

const fmtMoney = (value) => {
  const num = Number(value);
  if (value === undefined || value === null || value === '' || Number.isNaN(num)) return '¥0.00';
  return '¥' + num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
};

// 打开用户统计抽屉
const handleViewStatistics = async (row) => {
  statTarget.value = row;
  statDateRange.value = 'today';
  statDateRangeLabel.value = '今日';
  commonStat.value = null;
  sellerStat.value = null;
  statDrawerVisible.value = true;
  await fetchStatData();
};

// 拉取指定用户的通用 + 卖家统计
const fetchStatData = async () => {
  if (!statTarget.value) return;
  statLoading.value = true;
  statDateRangeLabel.value = (statDateOptions.find(t => t.value === statDateRange.value) || {}).label || statDateRange.value;
  try {
    const [commonRes, sellerRes] = await Promise.all([
      getAdminUserStat(statTarget.value.id),
      getAdminUserSellerStat(statTarget.value.id, statDateRange.value)
    ]);
    const commonBody = commonRes && commonRes.data;
    if (commonBody && commonBody.code === 200) {
      commonStat.value = commonBody.data || {};
    } else {
      commonStat.value = null;
      ElMessage.error((commonBody && commonBody.message) || '获取用户统计数据失败');
    }
    const sellerBody = sellerRes && sellerRes.data;
    if (sellerBody && sellerBody.code === 200) {
      sellerStat.value = sellerBody.data || {};
    } else {
      sellerStat.value = null;
      ElMessage.error((sellerBody && sellerBody.message) || '获取卖家统计数据失败');
    }
  } catch (err) {
    console.error('获取用户统计失败:', err);
    commonStat.value = null;
    sellerStat.value = null;
    ElMessage.error('获取用户统计失败：' + (err && err.message ? err.message : '网络异常'));
  } finally {
    statLoading.value = false;
  }
};
</script>

<style lang="scss" scoped>
.user-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .search-form {
    margin-bottom: 20px;
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }

  .avatar-uploader-container {
    display: flex;
    flex-direction: column;
    align-items: center;

    .el-avatar {
      margin-bottom: 10px;
    }
  }

  .avatar-name {
    width: 180px;
    text-overflow: ellipsis;
    overflow: hidden;
    white-space: nowrap;
    display: flex;
    align-items: center;

    .el-avatar {
      width: 25px;
      height: 25px;
      margin-right: 5px;
    }
  }
}

.base-visit-adjust-actions {
  display: flex;
  gap: 12px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.base-visit-adjust-tip {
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

.stat-drawer-body {
  padding-top: 4px;

  .stat-user-info {
    margin-bottom: 16px;
  }

  .stat-date-bar {
    margin-bottom: 16px;
  }

  .stat-section {
    margin-bottom: 20px;

    .stat-section-title {
      font-size: 15px;
      font-weight: 600;
      color: #303133;
      border-left: 3px solid #409eff;
      padding-left: 10px;
      margin-bottom: 12px;
    }

    .stat-grid {
      display: grid;
      grid-template-columns: repeat(3, 1fr);
      gap: 12px;
    }

    .stat-card {
      background: #fff;
      border: 1px solid #ebeef5;
      border-radius: 8px;
      padding: 14px 12px;
      text-align: center;

      .stat-label {
        font-size: 12px;
        color: #909399;
        margin-bottom: 6px;
      }

      .stat-value {
        font-size: 18px;
        font-weight: 700;
        color: #303133;
      }

      &.stat-card-money .stat-value {
        color: #e6a23c;
      }
    }
  }
}
</style>

<template>
  <div class="app-wrapper" :class="{ collapse: isCollapse }">
    <!-- 左侧菜单 -->
    <div class="sidebar-container">
      <div class="logo-container">
        <h1 class="logo">管理系统</h1>
      </div>
      <el-scrollbar>
        <el-menu
          :default-active="activeMenu"
          :collapse="isCollapse"
          background-color="#304156"
          text-color="#bfcbd9"
          active-text-color="#409EFF"
          unique-opened
          router
        >
          <sidebar-item
            v-for="route in sidebarRoutes"
            :key="route.path"
            :item="route"
            :base-path="route.path.startsWith('/') ? route.path : '/' + route.path"
          />
        </el-menu>
      </el-scrollbar>
    </div>

    <!-- 右侧内容 -->
    <div class="main-container">
      <!-- 顶部导航 -->
      <div class="navbar">
        <div class="left-menu">
          <div class="collapse-btn" @click="toggleSidebar">
            <el-icon v-if="isCollapse"><Expand /></el-icon>
            <el-icon v-else><Fold /></el-icon>
          </div>
          <breadcrumb />
        </div>
        <div class="right-menu">
          <!-- 当前管理员姓名：显示在原环境 UNKNOWN 徽章的位置 -->
          <el-tag type="info" effect="dark" class="admin-name-tag">{{ displayName }}</el-tag>

          <el-dropdown trigger="click" @command="handleCommand">
            <div class="avatar-container">
              <el-avatar :size="30" :src="userInfo.avatar" />
              <el-icon><CaretBottom /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <!-- 按要求：右上角头像区域**不提供**「权限分配」入口。
                     权限分配统一收在「管理员管理 → 管理员权限」（/admin-management/permissions）
                     与「系统设置 → 管理员设置」（/setting/admin）两处的列表行内按钮，
                     避免从头像菜单直接跳到权限分配页时绕过超管校验与操作码校验。 -->
                <el-dropdown-item command="profile">个人信息</el-dropdown-item>
               <!-- <el-dropdown-item command="password">修改密码</el-dropdown-item> -->
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <!-- 主要内容区域 -->
      <app-main />
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useStore } from 'vuex'
import { ElMessageBox } from 'element-plus'
import SidebarItem from './components/SidebarItem.vue'
import Breadcrumb from './components/Breadcrumb.vue'
import AppMain from './components/AppMain.vue'
import { ROUTE_PERMISSION, loadAdminPermissions } from '@/permission/menuPermissions'
import { adminOnlineHeartbeat } from '@/api'

const store = useStore()
const router = useRouter()
const route = useRoute()
// const userInfo = toRaw(store.state.userInfo)
const userInfo = ref({})
const permissionCodes = ref([])

// 2026-10-22 合并 master 后的修复说明：
// 原先这里内联了一份 ROUTE_PERMISSION 常量，与文件顶部 import 进来的
// @/permission/menuPermissions 同名，导致 vue/compiler-sfc 报
// "Identifier 'ROUTE_PERMISSION' has already been declared"，整页编译失败。
// 内联副本是抽离前的旧快照（61 条），权限码比共享模块（81 条）更粗，
// 例如 OrderComplaint 旧值 order:refund、新值 order:complaint，
// 保留它会覆盖细粒度判断造成越权展示，故整块删除，统一以共享模块为唯一事实来源。
// master 新增的 PythonOcrHealth 已迁移到该文件，此处不再重复声明。
// 权限编码与菜单的对应关系集中在 @/permission/menuPermissions（与后端
// AdminPermissionCatalog 一一对应），父菜单根据获权子菜单自动显示，
// 避免一处漏配就让某个菜单永远消失。

// 读取本地登录信息。
// 未登录（localStorage 无 userInfo）或数据损坏时 JSON.parse 会返回 null / 抛异常，
// 模板里 :src="userInfo.avatar" 就会抛 TypeError 导致整个后台白屏，这里统一兜底为空对象。
const readCachedUserInfo = () => {
	try {
		const raw = localStorage.getItem('userInfo')
		const parsed = raw ? JSON.parse(raw) : null
		return parsed && typeof parsed === 'object' ? parsed : {}
	} catch (e) {
		console.warn('[layout] userInfo 解析失败，已按未登录处理', e)
		return {}
	}
}
userInfo.value = readCachedUserInfo()

// 正式登录接口返回 userName / realName，本地免登历史数据可能使用 username / nickname。
// 右上角优先显示管理员姓名，姓名为空时才回退到登录账号，避免出现 UNKNOWN。
const displayName = computed(() => {
  const info = userInfo.value || {}
  const realName = String(info.realName || info.nickname || info.name || '').trim()
  if (realName && realName.toUpperCase() !== 'UNKNOWN') return realName
  const account = String(info.userName || info.username || '').trim()
  if (account && account.toUpperCase() !== 'UNKNOWN') return account
  return '管理员'
})

// 侧边栏折叠状态
const isCollapse = computed(() => store.getters.isCollapse)

// 当前激活的菜单
const activeMenu = computed(() => {
  return route.path
})

// 从路由配置中获取侧边栏菜单
const sidebarRoutes = computed(() => {
  // 获取路由配置中的主布局子路由
  const routes = router.options.routes.find(route => route.path === '/' && route.component)
  if (!routes) return []
  // 权限码初始为空数组：在权限接口返回之前不渲染任何需要授权的菜单，
  // 避免"先闪出全部菜单再消失"，也避免接口异常时误把全菜单当成有权。
  return filterRoutesByPermission(routes.children)
})

const filterRoutesByPermission = (items = []) => {
  return items.reduce((result, item) => {
    if (item.hidden) return result
    const children = filterRoutesByPermission(item.children || [])
    const required = ROUTE_PERMISSION[item.name]
    // 父级分组两种情况都算有权：
    //   1) 自己配了码且命中（如「系统设置」整页、单个叶子菜单）；
    //   2) 组内还有被授权的子菜单（如「三方配置」只分配了"域名管理"）。
    // 历史实现写成"有码就只看码"，导致只分配了某个子菜单时整个父级分组被隐藏，菜单凭空消失。
    const allowedByCode = item.name === 'SyncRule'
      ? permissionCodes.value.includes('sync:rules') || permissionCodes.value.includes('sync:tasks')
      : required ? permissionCodes.value.includes(required) : false
    const allowed = allowedByCode || children.length > 0
    if (!allowed) return result
    result.push(children.length > 0 ? { ...item, children } : item)
    return result
  }, [])
}

// ==================== 在线心跳 ====================
// 「在线人员统计」的口径是"最近 5 分钟内有活动"，而 last_seen_time 只在发起业务请求时更新。
// 历史现象：管理员登录后只要不点菜单，5 分钟后就从在线列表消失（会话其实还有效、token 也没过期）。
// 这里每 60 秒静默调一次心跳接口保活；关掉浏览器/标签后心跳停止，5 分钟后正常下线。
let heartbeatTimer = null

const stopHeartbeat = () => {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer)
    heartbeatTimer = null
  }
}

const startHeartbeat = () => {
  stopHeartbeat()
  const beat = () => {
    // 退出登录后不再续命（否则会一直挂着一个"在线"的幽灵会话）
    if (!localStorage.getItem('token')) return
    adminOnlineHeartbeat().catch(() => {
      /* 心跳失败静默处理：下次轮询会再试，不打扰用户 */
    })
  }
  beat()
  heartbeatTimer = setInterval(beat, 60 * 1000)
}

onMounted(async () => {
  try {
    const state = await loadAdminPermissions()
    // 关键：接口失败时不再"放开全部菜单"。
    // 改造前 permissionCodes 为 null 时直接返回全部路由，等于权限接口一挂（或被人为阻断）
    // 就恢复成全菜单，与"未分配菜单隐藏"完全相反。现在统一以返回的授权码为准，
    // 拿不到就只剩空菜单（真正的数据访问仍会被后端 403 拦住）。
    permissionCodes.value = Array.isArray(state?.codes) ? state.codes : []
  } catch (error) {
    permissionCodes.value = []
    console.error('加载管理员菜单权限失败', error)
  }
  startHeartbeat()
})

onUnmounted(stopHeartbeat)

// 切换侧边栏折叠状态
const toggleSidebar = () => {
  store.dispatch('toggleSidebar')
}

// 下拉菜单操作
const handleCommand = (command) => {
  switch (command) {
    case 'profile':
      router.push('/user/profile')
      break
    case 'password':
      router.push('/setting/password')
      break
    case 'logout':
      ElMessageBox.confirm('确定要退出登录吗?', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        store.dispatch('logout').then(() => {
          router.push('/login')
        })
      }).catch(() => {})
      break
  }
}

// getMenus().then(res=> {
// 	console.log('获取的一级菜单：',res)
// })
</script>

<style lang="scss" scoped>
.app-wrapper {
  position: relative;
  height: 100vh;
  width: 100%;
  display: flex;

  // 侧边栏
  .sidebar-container {
    width: 210px;
    height: 100%;
    background: #304156;
    transition: width 0.28s;
    overflow: hidden;
    display: flex;
    flex-direction: column;

    .logo-container {
      height: 60px;
      display: flex;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;

      .logo {
        color: #fff;
        font-size: 18px;
        margin: 0;
        white-space: nowrap;
      }
    }

    .el-scrollbar {
      flex: 1;
      overflow-y: auto;
      overflow-x: hidden;

      &::-webkit-scrollbar {
        width: 4px;
      }

      &::-webkit-scrollbar-track {
        background: transparent;
      }

      &::-webkit-scrollbar-thumb {
        background: rgba(255, 255, 255, 0.2);
        border-radius: 2px;

        &:hover {
          background: rgba(255, 255, 255, 0.3);
        }
      }
    }

    .el-menu {
      border-right: none;
    }
  }

  // 主内容区
  .main-container {
    flex: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;

    // 顶部导航
    .navbar {
      height: 60px;
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 0 20px;
      box-shadow: 0 1px 4px rgba(0, 21, 41, 0.08);

      .left-menu {
        display: flex;
        align-items: center;

        .collapse-btn {
          padding: 0 10px;
          cursor: pointer;
          font-size: 20px;
        }
      }

      .right-menu {
        display: flex;
        align-items: center;
        gap: 15px;

        .admin-name-tag {
          font-size: 14px;
          font-weight: 500;
        }

        .avatar-container {
          display: flex;
          align-items: center;
          cursor: pointer;

          .username {
            margin: 0 5px;
          }
        }
      }
    }
  }

  // 折叠状态
  &.collapse {
    .sidebar-container {
      width: 64px;

      .logo-container {
        .logo {
          display: none;
        }
      }
    }
  }
}
</style>

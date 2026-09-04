<template>
  <el-container class="layout">
    <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
      <div class="logo">
        <span v-if="!collapsed" class="logo-text">TDS 门票分销</span>
        <span v-else class="logo-mark">T</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="true"
        router
        background-color="#0e3f8c"
        text-color="#c7d7f0"
        active-text-color="#ffffff"
      >
        <el-menu-item v-for="m in visibleMenus" :key="m.path" :index="m.path">
          <el-icon v-if="m.meta.icon"><component :is="m.meta.icon" /></el-icon>
          <template #title>{{ m.meta.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-button link class="collapse-btn" :title="collapsed ? '展开菜单' : '收起菜单'" @click="collapsed = !collapsed">
            <el-icon :size="20"><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          </el-button>
          <span class="title">景区门票分销管理系统</span>
        </div>
        <div class="user">
          <el-dropdown @command="onCommand">
            <span class="user-link">
              {{ auth.username || '未登录' }}<el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>

  <el-dialog v-model="pwdVisible" title="修改密码" width="420px">
    <el-form ref="pwdRef" :model="pwd" :rules="pwdRules" label-width="90px">
      <el-form-item label="旧密码" prop="oldPassword">
        <el-input v-model="pwd.oldPassword" type="password" show-password />
      </el-form-item>
      <el-form-item label="新密码" prop="newPassword">
        <el-input v-model="pwd.newPassword" type="password" show-password />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="pwdVisible = false">取消</el-button>
      <el-button type="primary" :loading="pwdLoading" @click="submitPwd">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import menuConfig from '@/menu'
import { useAuthStore } from '@/store/auth'
import { removeToken } from '@/utils/auth'
import { changePassword } from '@/api/user'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdRef = ref()
const pwd = reactive({ oldPassword: '', newPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入旧密码', trigger: 'blur' }],
  newPassword: [{ required: true, message: '请输入新密码', trigger: 'blur' }]
}

const activeMenu = computed(() => route.path)

// 侧边栏折叠状态（本地记忆，刷新后保持）
const COLLAPSE_KEY = 'tds-aside-collapsed'
const collapsed = ref(localStorage.getItem(COLLAPSE_KEY) === '1')
watch(collapsed, (v) => localStorage.setItem(COLLAPSE_KEY, v ? '1' : '0'))

// 按角色过滤菜单(M1 角色数据就绪后生效; M0 全显示)
const visibleMenus = computed(() => {
  const roles = auth.roles
  if (!roles.length) return menuConfig
  return menuConfig.filter((m) => (m.meta.roles || []).some((r) => roles.includes(r)))
})

async function submitPwd() {
  await pwdRef.value.validate()
  pwdLoading.value = true
  try {
    await changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    ElMessage.success('密码已修改')
    pwdVisible.value = false
    pwd.oldPassword = ''
    pwd.newPassword = ''
  } finally {
    pwdLoading.value = false
  }
}

function onCommand(cmd) {
  if (cmd === 'logout') {
    removeToken()
    auth.logout()
    ElMessage.success('已退出登录')
    router.replace('/login')
  } else if (cmd === 'profile') {
    pwdVisible.value = true
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
}
.aside {
  background: var(--tds-navy);
  transition: width 0.25s ease;
  overflow-x: hidden;
}
.logo {
  height: 56px;
  line-height: 56px;
  text-align: center;
  color: #fff;
  font-weight: 600;
  letter-spacing: 0.02em;
  background: var(--tds-navy-deep);
}
.logo-mark {
  font-size: 18px;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e6e6e6;
}
.header-left {
  display: flex;
  align-items: center;
  gap: 6px;
}
.collapse-btn {
  padding: 4px;
  color: var(--tds-ink-2);
}
.title {
  font-size: 16px;
  font-weight: 600;
  color: var(--tds-ink);
}
.user-link {
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 4px;
}
.main {
  background: #f7f9fc;
}

/* 菜单：收起边框、统一 hover / 选中态为品牌蓝 */
.aside :deep(.el-menu) {
  border-right: none;
}
.aside :deep(.el-menu-item) {
  --el-menu-hover-bg-color: #163c7e;
}
.aside :deep(.el-menu-item.is-active) {
  background-color: var(--tds-blue);
  color: #fff;
  font-weight: 500;
}
</style>

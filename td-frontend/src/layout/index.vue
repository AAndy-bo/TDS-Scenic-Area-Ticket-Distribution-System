<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="logo">TDS 门票分销</div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="#1f2d3d"
        text-color="#bfcbd9"
        active-text-color="#409eff"
      >
        <el-menu-item v-for="m in visibleMenus" :key="m.path" :index="m.path">
          <el-icon v-if="m.meta.icon"><component :is="m.meta.icon" /></el-icon>
          <span>{{ m.meta.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="title">景区门票分销管理系统</span>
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
import { computed, reactive, ref } from 'vue'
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
  background: #1f2d3d;
}
.logo {
  height: 56px;
  line-height: 56px;
  text-align: center;
  color: #fff;
  font-weight: 600;
  background: #18222e;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e6e6e6;
}
.title {
  font-size: 16px;
  font-weight: 600;
}
.user-link {
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 4px;
}
.main {
  background: #f0f2f5;
}
</style>

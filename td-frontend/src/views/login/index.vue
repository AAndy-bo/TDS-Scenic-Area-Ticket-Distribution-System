<template>
  <div class="login-wrap">
    <el-card class="login-card">
      <h2 class="title">TDS 景区门票分销系统</h2>
      <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent="onSubmit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            show-password
            :prefix-icon="Lock"
            @keyup.enter="onSubmit"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" class="submit" @click="onSubmit">登录</el-button>
        </el-form-item>
      </el-form>
      <div class="hint">演示账号: admin / admin123 · operator / op123456 · channel / ch123456</div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { User, Lock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { login } from '@/api/user'
import { useAuthStore } from '@/store/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function onSubmit() {
  await formRef.value.validate()
  loading.value = true
  try {
    // 后端返回 Result: { token, user }
    const data = await login(form)
    auth.setAuth(data.token, data.user)
    ElMessage.success('登录成功')
    router.replace(route.query.redirect || '/dashboard')
  } catch (e) {
    // 错误已在 request 拦截器提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  /* 品牌藏蓝底 + 两处柔和径向光晕，替代原 45° 线性蓝渐变（通用 AI 指纹） */
  background:
    radial-gradient(circle at 18% 14%, rgba(61, 123, 217, 0.38) 0%, rgba(14, 63, 140, 0) 55%),
    radial-gradient(circle at 84% 82%, rgba(255, 193, 7, 0.14) 0%, rgba(14, 63, 140, 0) 50%),
    var(--tds-navy);
}
.login-card {
  width: 380px;
  border: none;
  border-radius: 12px;
  box-shadow: 0 18px 48px rgba(10, 47, 107, 0.32);
}
.title {
  text-align: center;
  margin: 0 0 4px;
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.01em;
  color: var(--tds-navy);
}
.login-card .el-form {
  margin-top: 20px;
}
.submit {
  width: 100%;
}
.hint {
  text-align: center;
  font-size: 12px;
  color: var(--tds-ink-3);
  line-height: 1.6;
}
</style>

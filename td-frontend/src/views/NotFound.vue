<template>
  <div class="notfound">
    <div class="code tds-figure">404</div>
    <h1 class="title">页面不存在</h1>
    <p class="desc">你访问的地址没有对应的功能页面。可能是链接已失效、功能尚未上线，或当前角色无权访问。</p>
    <div class="actions">
      <el-button type="primary" @click="goHome">返回首页看板</el-button>
      <el-button @click="goBack">返回上一页</el-button>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()

const goHome = () => router.push('/dashboard')

const goBack = () => {
  // 无历史记录时兜底回看板，避免点了没反应
  if (window.history.length > 1) router.back()
  else router.push('/dashboard')
}
</script>

<style scoped>
.notfound {
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 40px 20px;
}
.code {
  font-size: 96px;
  font-weight: 600;
  color: var(--tds-tint-1);
  letter-spacing: -0.03em;
  line-height: 1;
}
.title {
  margin: 16px 0 8px;
  font-size: 24px;
  font-weight: 600;
  color: var(--tds-navy);
}
.desc {
  margin: 0 0 24px;
  color: var(--tds-ink-2);
  font-size: 14px;
  max-width: 44ch;
  line-height: 1.7;
}
.actions {
  display: flex;
  gap: 12px;
}
</style>

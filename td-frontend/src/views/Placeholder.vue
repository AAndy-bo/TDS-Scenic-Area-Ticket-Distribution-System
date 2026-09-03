<template>
  <div class="placeholder">
    <el-icon class="icon"><Document /></el-icon>
    <h3>{{ title }}</h3>
    <el-alert type="warning" :closable="false" :title="`${title} 页(M0 骨架, 待 M1-M5 填充业务)`" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => route.meta.title || '页面')
</script>

<style scoped>
.placeholder {
  padding: 40px;
  text-align: center;
}
.icon {
  font-size: 48px;
  color: #c0c4cc;
}
</style>

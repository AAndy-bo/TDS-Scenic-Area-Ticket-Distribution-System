<template>
  <div class="chat">
    <el-card class="chat-card" shadow="never">
      <template #header>
        <div class="chat-header">
          <span>AI 智能客服</span>
          <el-tag size="small" type="info">基于政策知识库 RAG 问答</el-tag>
          <el-button link type="primary" class="new-btn" @click="newSession">新会话</el-button>
        </div>
      </template>

      <div ref="scrollRef" class="messages" v-loading="thinking">
        <el-empty v-if="messages.length === 0" description="向客服提问吧，例如：门票可以退改吗？" />

        <div
          v-for="(m, i) in messages"
          :key="i"
          class="msg-row"
          :class="m.role === 'user' ? 'right' : 'left'"
        >
          <div class="avatar" :class="m.role">
            <el-icon v-if="m.role === 'user'"><User /></el-icon>
            <el-icon v-else><ChatDotRound /></el-icon>
          </div>
          <div class="bubble-wrap">
            <div class="bubble" :class="m.role">
              <span v-if="m.role === 'assistant' && m.degraded" class="degraded-tag">降级模式</span>
              <div class="text" v-html="renderText(m.content)"></div>
            </div>
            <div v-if="m.role === 'assistant' && m.sources && m.sources.length" class="sources">
              <span class="src-label">政策来源：</span>
              <el-tag
                v-for="s in m.sources"
                :key="s.documentId"
                class="src-chip"
                size="small"
                effect="plain"
                type="primary"
              >
                {{ s.docTitle || ('文档#' + s.documentId) }}
                <span v-if="s.score != null" class="src-score">{{ scoreText(s.score) }}</span>
              </el-tag>
            </div>
          </div>
        </div>
      </div>

      <div class="input-bar">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="输入您的问题，Enter 发送 / Shift+Enter 换行"
          @keydown.enter.exact.prevent="send"
        />
        <el-button type="primary" :loading="thinking" @click="send">发送</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { nextTick, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { aiChat } from '@/api/ai'

const input = ref('')
const thinking = ref(false)
const sessionNo = ref('')
const messages = ref([])
const scrollRef = ref(null)

const send = async () => {
  const q = input.value.trim()
  if (!q) return
  if (thinking.value) return
  messages.value.push({ role: 'user', content: q })
  input.value = ''
  thinking.value = true
  await scrollBottom()
  try {
    const res = await aiChat({ sessionNo: sessionNo.value || '', question: q })
    if (res.sessionNo) sessionNo.value = res.sessionNo
    messages.value.push({
      role: 'assistant',
      content: res.answer || '（暂无回答）',
      sources: res.sources || [],
      degraded: !!res.degraded
    })
    if (res.degraded) {
      ElMessage.warning('AI 大模型当前未就绪，已走降级兜底，回答仅供参考')
    }
  } catch (e) {
    messages.value.push({ role: 'assistant', content: '服务异常，请稍后再试。' })
  } finally {
    thinking.value = false
    await scrollBottom()
  }
}

const newSession = () => {
  sessionNo.value = ''
  messages.value = []
  ElMessage.info('已开始新会话')
}

const scoreText = (s) => '·' + (Number(s) * 100).toFixed(0) + '%'

// 极简文本渲染: 保留换行; 不做完整 markdown, 仅把 \n 转 <br>
const renderText = (t) => {
  if (!t) return ''
  return String(t).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/\n/g, '<br/>')
}

const scrollBottom = async () => {
  await nextTick()
  if (scrollRef.value) scrollRef.value.scrollTop = scrollRef.value.scrollHeight
}

onMounted(scrollBottom)
</script>

<style scoped>
.chat {
  padding: 8px;
  /* 先写 vh 兜底，再用 dvh 覆盖：移动端地址栏收起时不会跳动 */
  height: calc(100vh - 120px);
  height: calc(100dvh - 120px);
  min-height: 420px;
}
.chat-card { height: 100%; display: flex; flex-direction: column; }
.chat-header { display: flex; align-items: center; gap: 10px; }
.new-btn { margin-left: auto; }
.messages { flex: 1; overflow-y: auto; padding: 12px 4px; min-height: 200px; }
.msg-row { display: flex; gap: 10px; margin-bottom: 16px; }
.msg-row.right { flex-direction: row-reverse; }
.avatar { width: 34px; height: 34px; border-radius: 50%; display: flex; align-items: center; justify-content: center; color: #fff; flex-shrink: 0; }
.avatar.user { background: var(--tds-blue); }
.avatar.assistant { background: var(--tds-blue-mid); }
.bubble-wrap { max-width: 76%; }
.bubble { padding: 10px 14px; border-radius: 10px; line-height: 1.6; word-break: break-word; }
.bubble.user { background: var(--tds-tint-1); color: var(--tds-ink); }
.bubble.assistant { background: var(--tds-tint-2); color: var(--tds-ink); }
.degraded-tag { display: inline-block; font-size: 11px; color: #e6a23c; margin-right: 6px; }
.sources { margin-top: 8px; display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.src-label { color: #909399; font-size: 12px; }
.src-chip { cursor: default; }
.src-score { color: #909399; margin-left: 4px; }
.input-bar { display: flex; gap: 10px; align-items: flex-end; padding-top: 10px; border-top: 1px solid #f0f0f0; }
.input-bar .el-button { flex-shrink: 0; }
</style>

<template>
  <div class="account-page">
    <p class="eyebrow">INBOX</p>
    <h1 class="page-title">站内信</h1>
    <p class="page-subtitle">库存转移、商品交易和账号相关提醒都会发送到这里。</p>
    <Feedback :message="error" :error="Boolean(error)" />
    <ProLoading v-if="loading" />
    <div v-else-if="messages.length" class="message-list">
      <article v-for="item in messages" :key="item.id" class="message-card" :class="{ unread: !item.read }">
        <div class="message-mark">{{ item.read ? '✓' : '✉' }}</div>
        <div class="message-copy"><div class="message-title">{{ item.title }} <span v-if="!item.read" class="pill pill-orange">未读</span></div><p>{{ item.content }}</p><small>{{ new Date(item.createdAt).toLocaleString('zh-CN') }}</small></div>
        <ProButton v-if="!item.read" tone="secondary" @click="markRead(item)">标为已读</ProButton>
      </article>
    </div>
    <div v-else class="empty-state">目前没有站内信。</div>
  </div>
</template>

<script setup>
import ProButton from '../../components/ProButton.vue'
import { onMounted, onUnmounted, ref } from 'vue'
import { api } from '../../services/api'
import ProLoading from '../../components/ProLoading.vue'
import Feedback from '../../components/Feedback.vue'

const messages = ref([])
const error = ref('')
const loading = ref(true)
function sortMessages(items) {
  return [...items].sort((a, b) => Number(Boolean(a.read)) - Number(Boolean(b.read))
    || new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
}
function onNewNotice(event) {
  const incoming = event.detail || []
  messages.value = sortMessages([...incoming, ...messages.value.filter(item => !incoming.some(next => next.id === item.id))])
}
onMounted(() => {
  load()
  window.addEventListener('snapbuy:new-notice', onNewNotice)
})
onUnmounted(() => window.removeEventListener('snapbuy:new-notice', onNewNotice))
async function load() { try { messages.value = sortMessages(await api('/user/messages')) } catch (e) { error.value = e.message } finally { loading.value = false } }
async function markRead(item) {
  try {
    await api('/user/messages/read', { id: item.id })
    item.read = true
    messages.value = sortMessages(messages.value)
  } catch (e) { error.value = e.message }
}
</script>

<style scoped>
.message-list { display: grid; grid-template-columns: minmax(0, 1fr); align-content: start; gap: 10px; }
.message-card { display: flex; align-items: start; gap: 13px; padding: 15px; border: 1px solid var(--line); border-radius: 16px; background: #fff; }
.message-card.unread { border-color: #f1c8bb; background: #fffaf7; }
.message-mark { width: 36px; height: 36px; display: grid; flex: 0 0 auto; place-items: center; border-radius: 12px; color: var(--accent-dark); background: var(--accent-soft); }
.message-copy { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.message-title { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; font-size: 14px; font-weight: 800; }
.message-title .pill { white-space: nowrap; }
.message-copy p { margin: 6px 0; color: #485970; font-size: 13px; line-height: 1.7; }
.message-copy small { color: var(--muted); font-size: 12px; }
.message-card .button { min-height: 32px; padding: 0 10px; white-space: nowrap; }
@media (max-width: 650px) {
  .message-card { display: grid; grid-template-columns: auto minmax(0, 1fr); gap: 9px; padding: 11px; }
  .message-mark { width: 28px; height: 28px; }
  .message-card .button { grid-column: 2; justify-self: end; font-size: 12px; }
}
</style>

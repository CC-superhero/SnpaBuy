<template>
  <div class="account-page">
    <p class="eyebrow">INBOX</p>
    <h1 class="page-title">站内信</h1>
    <p class="page-subtitle">库存转移、商品交易和账号相关提醒都会发送到这里。</p>
    <Feedback :message="error" :error="Boolean(error)" />
    <div v-if="pending || messages.length" class="message-list" :aria-busy="loading">
      <article v-for="item in messages" :key="item.id" class="message-card" :class="{ unread: !item.read }">
        <div class="message-mark">{{ item.read ? '✓' : '✉' }}</div>
        <div class="message-copy">
          <div class="message-title">
            {{ item.title }}
            <span v-if="!item.read" class="pill pill-orange">未读</span>
          </div>
          <p>{{ item.content }}</p>
          <small>{{ dateTime(item.createdAt) }}</small>
        </div>
        <ProButton v-if="!item.read" tone="secondary" :disabled="loading" :loading="markingRead.has(item.id)" @click="markRead(item)">标为已读</ProButton>
      </article>
    </div>
    <div v-else-if="!error" class="empty-state">目前没有站内信。</div>
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import { dateTime } from '@/utils/format'
import { onMounted, onUnmounted, ref } from 'vue'
import { listMessages, readMessage } from '@/api/user/message'
import ProButton from '@/components/ProButton.vue'
import Feedback from '@/components/Feedback.vue'

defineOptions({ name: 'Message' })

const { loading, pending, cached, remember } = useUserPage('messages')
const messages = ref(cached ?? [])
const markingRead = ref(new Set())
const error = ref('')

function sortMessages(items) {
  return [...items].sort(
    (a, b) =>
      Number(Boolean(a.read)) - Number(Boolean(b.read)) ||
      new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
  )
}

function onNewNotice(event) {
  const incoming = event.detail || []
  messages.value = sortMessages([
    ...incoming,
    ...messages.value.filter((item) => !incoming.some((next) => next.id === item.id))
  ])
  if (!loading.value) remember(messages.value)
}

onMounted(() => {
  getList()
  window.addEventListener('snapbuy:new-notice', onNewNotice)
})

onUnmounted(() => window.removeEventListener('snapbuy:new-notice', onNewNotice))

async function getList() {
  try {
    messages.value = sortMessages(await listMessages())
    remember(messages.value)
  } catch (e) {
    messages.value = []
    remember(null)
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function markRead(item) {
  if (markingRead.value.has(item.id)) return
  markingRead.value.add(item.id)
  try {
    await readMessage(item.id)
    item.read = true
    messages.value = sortMessages(messages.value)
    remember(messages.value)
  } catch (e) {
    error.value = e.message
  } finally {
    markingRead.value.delete(item.id)
  }
}
</script>

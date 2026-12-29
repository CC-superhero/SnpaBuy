<template>
  <ProModal :open="Boolean(action)" :title="action?.title" :busy="busy" compact @close="$emit('close')">
    <ProForm v-if="action" class="action-form" @submit="submit">
      <p>{{ action.description }}</p>
      <ProSelect
        v-if="action.kind === 'transfer'"
        v-model="targetUserId"
        label="接收用户"
        placeholder="请选择用户"
        :options="transferUsers"
      />
      <p v-if="action.kind === 'transfer' && usersLoading" class="action-hint">正在加载可选用户…</p>
      <p v-else-if="action.kind === 'transfer' && !transferUsers.length" class="action-hint">
        没有可转入的其他有效用户。
      </p>
      <ProInput
        v-if="action.kind === 'transfer' || action.kind === 'adjust'"
        v-model="quantity"
        type="number"
        :min="action.kind === 'transfer' ? '1' : '0'"
        step="1"
        :label="action.kind === 'transfer' ? '转移数量' : '新数量（设为 0 将移除库存）'"
        required
      />
      <ProInput
        v-if="action.kind === 'transfer'"
        v-model="reason"
        label="转移原因（选填）"
        placeholder="请填写转移原因"
      />
      <ProInput
        v-if="action.kind === 'points' || action.kind === 'coupons'"
        v-model="amount"
        :label="action.kind === 'points' ? '积分数量' : '优惠券面额（元）'"
        type="number"
        min="0.01"
        step="0.01"
        required
      />
      <Feedback :message="error" error />
      <div class="admin-modal-actions">
        <ProButton tone="secondary" :disabled="busy" @click="$emit('close')">取消</ProButton>
        <ProButton type="submit" :tone="action.danger ? 'danger' : 'primary'" :loading="busy">
          {{ action.title }}
        </ProButton>
      </div>
    </ProForm>
  </ProModal>
</template>

<script setup>
import { ref, watch } from 'vue'
import ProInput from '@/components/ProInput.vue'
import ProSelect from '@/components/ProSelect.vue'
import ProButton from '@/components/ProButton.vue'
import ProForm from '@/components/ProForm.vue'
import ProModal from '@/components/ProModal.vue'
import Feedback from '@/components/Feedback.vue'
import { listUsers } from '@/api/admin/user'

const props = defineProps({ action: Object })
const emit = defineEmits(['close', 'saved'])
const busy = ref(false)
const error = ref('')
const targetUserId = ref(null)
const quantity = ref('')
const reason = ref('')
const amount = ref('')
const transferUsers = ref([])
const usersLoading = ref(false)

watch(
  () => props.action,
  (action) => {
    if (!action) return
    error.value = ''
    reason.value = ''
    targetUserId.value = null
    quantity.value = action.quantity
    amount.value = action.amount
    transferUsers.value = []
    if (action.kind === 'transfer') loadTransferUsers(action.ownerId)
  }
)

async function loadTransferUsers(ownerId) {
  usersLoading.value = true
  try {
    const users = await listUsers({ inviterId: null, keyword: '', nickname: '', phone: '', status: 1 })
    transferUsers.value = users
      .filter((user) => user.id !== ownerId)
      .map((user) => ({ value: user.id, label: `${user.nickname} · ${user.phone}` }))
  } catch (e) {
    error.value = e.message
  } finally {
    usersLoading.value = false
  }
}

async function submit() {
  if (busy.value) return
  const { kind, execute, id, quantity: available } = props.action
  if (kind === 'transfer' && Number(quantity.value) > available) {
    error.value = '转移数量超出当前库存'
    return
  }
  if (kind === 'transfer' && (!targetUserId.value || targetUserId.value === props.action.ownerId)) {
    error.value = '请选择库存持有人以外的有效用户'
    return
  }
  const bodies = {
    points: { amount: Number(amount.value), memo: '后台积分发放' },
    coupons: { amount: Number(amount.value) },
    transfer: { targetUserId: targetUserId.value, quantity: Number(quantity.value), reason: reason.value },
    adjust: { quantity: Number(quantity.value), reason: '后台调整' }
  }
  busy.value = true
  error.value = ''
  try {
    await execute(id, bodies[kind])
    emit('saved', props.action)
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="storefront-section">
    <ProForm class="storefront-filters" @submit="handleQuery">
      <ProInput v-model="query.productName" label="商品名称" placeholder="请输入商品名称" clearable />
      <ProSelect v-model="query.orderType" label="订单类型" :options="orderTypes" clearable />
      <ProInput v-model="query.number" :label="waiting ? '支付号' : '订单编号'"
        :placeholder="waiting ? '请输入支付号' : '请输入订单编号'" clearable />
      <div class="storefront-filter-actions">
        <ProButton type="submit" :disabled="!waiting && loading">查询</ProButton>
        <ProButton tone="secondary" @click="resetQuery">重置</ProButton>
      </div>
    </ProForm>
    <Feedback :message="waiting ? pendingError : error" :error="Boolean(waiting ? pendingError : error)" />
    <div v-if="!pendingOnly" class="admin-toolbar-actions">
      <ProButton :tone="waiting ? 'secondary' : 'primary'" @click="waiting = false">已成交</ProButton>
      <ProButton :tone="waiting ? 'primary' : 'secondary'" @click="showWaiting">待支付（{{ holds.length }}）</ProButton>
    </div>
    <PaymentDialog ref="dialog" @finish="finish" @leave="loadWaiting" />
    <Feedback :message="notice" />
    <DataList v-if="waiting" :columns="holdColumns" :items="filteredHolds" :query-key="holdQueryKey"
      :refresh="loadWaiting" :empty="pendingError ? '' : '暂无符合条件的待支付订单'">
      <template #payable="{ item }">¥{{ money(item.payable) }}</template>
      <template #actions="{ item }">
        <ProButton tone="secondary" @click="dialog.resume(item.id)">继续支付 / 取消</ProButton>
      </template>
    </DataList>
    <DataList v-else
      :paginate="false"
      :columns="columns"
      :items="items"
      :loading="loading"
      :mask="false"
      :refresh="getList"
      :empty="error || pending ? '' : '暂时没有订单记录。'"
    >
      <template #imageUrl="{ item }">
        <ProfileImage class="data-list-image" :src="item.imageUrl" :alt="item.productName" />
      </template>
      <template #orderType="{ item }">
        <span class="pill">{{ orderTypeName(item.orderType) }}</span>
      </template>
      <template #amount="{ item }">¥{{ money(item.amount) }}</template>
      <template #simulatedPaid="{ item }">¥{{ money(item.simulatedPaid) }}</template>
      <template #createdAt="{ item }">{{ dateTime(item.createdAt) }}</template>
      <template #actions="{ item }"><ProButton tone="secondary" :disabled="loading" @click="detail = item">详情</ProButton></template>
    </DataList>
    <Pagination v-if="!waiting" :page="page" :size="size" :total="total" :loading="loading"
      @update:page="changePage" @update:size="changeSize" />
    <ProModal :open="Boolean(detail)" title="订单详情" compact @close="detail = null">
      <div v-if="detail" class="order-detail">
        <ProfileImage class="order-detail-image" :src="detail.imageUrl" :alt="detail.productName" />
        <strong>订单 #{{ detail.id }} · {{ orderTypeName(detail.orderType) }}</strong>
        <p>商品：{{ detail.productName }}　数量：{{ detail.quantity }}</p>
        <p>买家：{{ detail.buyerNickname }}（手机号：{{ detail.buyerPhone }}）</p>
        <p>卖家：{{ detail.sellerNickname }}（手机号：{{ detail.sellerPhone }}）</p>
        <p>商品金额：¥{{ money(detail.amount) }}　积分抵扣：¥{{ money(detail.pointsDiscount) }}</p>
        <p>优惠券抵扣：¥{{ money(detail.couponDiscount) }}　模拟实付：¥{{ money(detail.simulatedPaid) }}</p>
        <p>下单时间：{{ dateTime(detail.createdAt) }}</p>
      </div>
    </ProModal>
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import { computed, onMounted, onScopeDispose, reactive, ref } from 'vue'
import PaymentDialog from '@/components/PaymentDialog.vue'
import { pendingPayments } from '@/api/user/payment'
import { listOrders } from '@/api/user/order'
import { money, dateTime, orderTypeName } from '@/utils/format'
import Pagination from '@/components/Pagination.vue'
import DataList from '@/components/DataList.vue'
import Feedback from '@/components/Feedback.vue'
import ProButton from '@/components/ProButton.vue'
import ProForm from '@/components/ProForm.vue'
import ProInput from '@/components/ProInput.vue'
import ProSelect from '@/components/ProSelect.vue'
import ProModal from '@/components/ProModal.vue'
import ProfileImage from '@/components/ProfileImage.vue'

const page = ref(1)
const size = ref(5)
let version = 0

function changePage(value) {
  page.value = value
  getList()
}

function changeSize(value) {
  size.value = value
  changePage(1)
}

defineOptions({ name: 'Order' })
const props = defineProps({ pendingOnly: Boolean })

const waiting = ref(props.pendingOnly)
const defaults = { productName: '', orderType: '', number: '' }
const orderQuery = reactive({ ...defaults })
const holdQuery = reactive({ ...defaults })
const query = computed(() => waiting.value ? holdQuery : orderQuery)
const orderTypes = computed(() => (waiting.value ? [1, 2] : [1, 2, 99]).map(value => ({ value, label: orderTypeName(value) })))
let applied = defaults
const appliedHold = ref(defaults)
const holdQueryKey = ref(0)

function handleQuery() {
  const { productName, orderType, number } = query.value
  const filters = { productName: productName.trim(), orderType, number: number.trim() }
  if (waiting.value) {
    appliedHold.value = filters
    holdQueryKey.value++
  } else {
    applied = filters
    changePage(1)
  }
}

function resetQuery() {
  Object.assign(query.value, defaults)
  handleQuery()
}

const { loading, pending, cached, remember } = useUserPage('orders', () => [page.value, size.value, applied])
if (props.pendingOnly) loading.value = pending.value = false
const total = ref(cached?.totalElements ?? 0)
const items = ref(cached?.items ?? []),
  detail = ref(null),
  error = ref('')
const columns = [
  { key: 'orderType', label: '订单类型' },
  { key: 'id', label: '订单编号', minWidth: 190 },
  { key: 'imageUrl', label: '商品图片', image: true, minWidth: 96 },
  { key: 'productName', label: '商品名称', minWidth: 190 },
  { key: 'quantity', label: '数量' },
  { key: 'amount', label: '商品金额' },
  { key: 'simulatedPaid', label: '模拟实付' },
  { key: 'createdAt', label: '下单时间', minWidth: 180 }
]

async function getList() {
  const request = ++version
  loading.value = true
  try {
    const result = await listOrders({
      page: page.value, size: size.value, productName: applied.productName,
      orderType: applied.orderType || null, orderId: applied.number || null
    })
    if (request !== version) return
    total.value = result.totalElements
    items.value = result.items
    remember({ ...result, items: items.value.map(({ buyerPhone, sellerPhone, ...row }) => row) })
    error.value = ''
  } catch (e) {
    if (request !== version) return
    total.value = 0
    items.value = []
    remember(null)
    error.value = e.message
  } finally {
    if (request === version) loading.value = false
  }
}

const dialog = ref(null)
const holds = ref([])
const filteredHolds = computed(() => {
  const { productName, orderType, number } = appliedHold.value
  const keyword = productName.toLowerCase()
  return holds.value.filter(row => (!number || row.id === number)
    && (!orderType || row.orderType === orderType)
    && (!keyword || row.productName.toLowerCase().includes(keyword)))
})
const notice = ref('')
const holdColumns = [
  { key: 'orderType', label: '订单类型', format: orderTypeName },
  { key: 'id', label: '支付号', minWidth: 195 },
  { key: 'productName', label: '商品名称', minWidth: 180 },
  { key: 'sellerName', label: '收款方' },
  { key: 'quantity', label: '数量' },
  { key: 'payable', label: '模拟应付' }
]
let revision = 0
let expiryTimer
const pendingError = ref('')
async function loadWaiting() {
  const id = ++revision
  clearTimeout(expiryTimer)
  try {
    const rows = await pendingPayments()
    if (id !== revision) return
    holds.value = rows
    pendingError.value = ''
    if (rows.length) {
      // 按服务端时间等到最近一笔到期，留一个后台超时任务周期再查单。
      const next = Math.min(...rows.map(row => row.expiresAt - row.serverTime))
      expiryTimer = setTimeout(loadWaiting, Math.max(0, next) + 1100)
    }
  } catch (e) {
    if (id === revision) pendingError.value = e.message
  }
}
function resumeWaiting() {
  if (!document.hidden) loadWaiting()
}
function showWaiting() {
  waiting.value = true
  loadWaiting()
}
function finish(result) {
  notice.value = { 2: '支付成功，订单号：' + result.orderId, 4: '订单已超时', 3: '订单已取消' }[result.status]
  waiting.value = props.pendingOnly || result.status !== 2
  if (!props.pendingOnly) changePage(1)
  loadWaiting()
}
onMounted(() => {
  document.addEventListener('visibilitychange', resumeWaiting)
  if (!props.pendingOnly) getList()
  loadWaiting()
  dialog.value.recover()
})
onScopeDispose(() => {
  revision++
  clearTimeout(expiryTimer)
  document.removeEventListener('visibilitychange', resumeWaiting)
})
</script>

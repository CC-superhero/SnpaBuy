<template>
  <section class="storefront-section">
    <header class="page-heading"><div><p class="eyebrow">ACCOUNT</p><h1>我的订单</h1><p>查看抢购订单和闲置商品交易记录。</p></div></header>
    <Feedback :message="error" :error="Boolean(error)" />
    <ProLoading v-if="loading" />
    <DataList v-else-if="!error" :columns="columns" :items="items" :paginate="false" empty="暂时没有订单记录。">
      <template #imageUrl="{ item }"><ProfileImage class="data-list-image" :src="item.imageUrl" :alt="item.productName" /></template>
      <template #orderType="{ item }"><span class="pill">{{ typeName(item.orderType) }}</span></template>
      <template #amount="{ item }">¥{{ money(item.amount) }}</template>
      <template #simulatedPaid="{ item }">¥{{ money(item.simulatedPaid) }}</template>
      <template #createdAt="{ item }">{{ dateTime(item.createdAt) }}</template>
      <template #actions="{ item }"><ProButton tone="secondary" @click="detail = item">详情</ProButton></template>
    </DataList>
    <ProModal :open="Boolean(detail)" title="订单详情" compact @close="detail = null">
      <div v-if="detail" class="order-detail">
        <ProfileImage class="order-detail-image" :src="detail.imageUrl" :alt="detail.productName" />
        <strong>订单 #{{ detail.id }} · {{ typeName(detail.orderType) }}</strong>
        <p>商品：{{ detail.productName }}　数量：{{ detail.quantity }}</p>
        <p>买家：{{ detail.buyerNickname }}（手机号：{{ detail.buyerPhone }}）</p>
        <p>卖家：{{ detail.sellerNickname }}（手机号：{{ detail.sellerPhone }}）</p>
        <p>商品金额：¥{{ money(detail.amount) }}　积分抵扣：¥{{ money(detail.pointsDiscount) }}</p>
        <p>优惠券抵扣：¥{{ money(detail.couponDiscount) }}　模拟实付：¥{{ money(detail.simulatedPaid) }}</p>
        <p>下单时间：{{ dateTime(detail.createdAt) }}</p>
      </div>
    </ProModal>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../../services/api'
import DataList from '../../components/DataList.vue'
import Feedback from '../../components/Feedback.vue'
import ProLoading from '../../components/ProLoading.vue'
import ProButton from '../../components/ProButton.vue'
import ProModal from '../../components/ProModal.vue'
import ProfileImage from '../../components/ProfileImage.vue'

const items = ref([]), detail = ref(null), loading = ref(false), error = ref('')
const columns = [
  { key: 'orderType', label: '订单类型' },
  { key: 'id', label: '订单编号', minWidth: 160 },
  { key: 'imageUrl', label: '商品图片', image: true, minWidth: 96 },
  { key: 'productName', label: '商品名称', minWidth: 190 },
  { key: 'quantity', label: '数量' },
  { key: 'amount', label: '商品金额' },
  { key: 'simulatedPaid', label: '模拟实付' },
  { key: 'createdAt', label: '下单时间', minWidth: 180 },
]
function typeName(type) { return ({ FLASH_SALE: '限时抢购', MARKETPLACE: '闲置交易', LEGACY: '历史库存' })[type] || '订单' }
function money(value) { return Number(value || 0).toFixed(2) }
function dateTime(value) { return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '—' }
async function load() {
  loading.value = true
  try { items.value = await api('/user/orders'); error.value = '' }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
}
onMounted(load)
</script>

<style scoped>
.order-detail { display: grid; gap: 10px; color: var(--ink); }
.order-detail p { margin: 0; line-height: 1.6; }
.order-detail-image { width: min(100%, 360px); height: 230px; border-radius: 12px; }
</style>

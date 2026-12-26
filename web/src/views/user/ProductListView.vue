<template>
  <div class="storefront-section">
    <ProForm class="storefront-filters" @submit="queryProducts">
      <ProInput v-model="draft.name" label="商品名称" placeholder="输入商品名称" />
      <ProSelect v-model="draft.status" label="商品状态" :options="statuses" />
      <div class="price-range">
        <span>商品价格：</span>
        <ProInput v-model="draft.minPrice" aria-label="最低价格" type="number" min="0" step="0.01" placeholder="最低价" />
        <span>至</span>
        <ProInput v-model="draft.maxPrice" aria-label="最高价格" type="number" min="0" step="0.01" placeholder="最高价" />
      </div>
      <ProInput v-for="bound in bounds" :key="bound.key" v-model="draft[bound.key]"
        class="date-range" :label="bound.label" type="date" placeholder="请选择时间" />
      <div class="storefront-filter-actions">
        <ProButton type="submit" :loading="loading">查询</ProButton>
        <ProButton tone="secondary" @click="resetDraft">重置</ProButton>
      </div>
    </ProForm>
    <Feedback :message="error" :error="Boolean(error)" />
    <div class="storefront-results">
      <ProLoading v-if="loading && !products.length" class="storefront-loading">商品加载中…</ProLoading>
      <div v-else-if="products.length" class="product-grid">
        <SpotlightCard v-for="product in products" :key="product.id" as="article" class="product-card">
          <div class="product-image" :class="{ 'market-product-image': market }">
            <ProfileImage :src="product.imageUrl" :alt="product.name" loading="lazy" decoding="async" />
            <span class="product-badge">{{ statusLabel(product) }}</span>
          </div>
          <div class="product-info">
            <h3 class="product-title"><ProButton tone="plain" class="product-trigger" @click="detail = product">{{ product.name }}</ProButton></h3>
            <p class="product-desc">{{ product.description || '点击查看商品详情' }}</p>
            <div class="product-price"><small>¥</small>{{ money(product.price) }}</div>
            <div class="stock-caption"><span>剩余 {{ product.remainingQuantity }} 件</span><span v-if="!market">共 {{ product.totalQuantity }} 件</span></div>
            <progress v-if="!market" class="stock-track" :value="product.remainingQuantity" :max="product.totalQuantity" aria-label="库存余量"></progress>
            <div class="product-card-bottom">
              <span class="sale-status">{{ dateLabel }} {{ date(product.saleStartAt) }}</span>
              <RouterLink v-if="canBuy(product)" class="button button-primary" :to="checkout(product)">{{ buyLabel }} →</RouterLink>
              <ProButton v-else tone="secondary" disabled>{{ statusLabel(product) }}</ProButton>
            </div>
          </div>
        </SpotlightCard>
      </div>
      <div v-else-if="!error" class="empty-state">没有符合条件的商品。</div>
      <div v-if="totalElements" class="storefront-pagination">
        <span>共 {{ totalElements }} 款，每页 6 款</span>
        <div>
          <ProButton tone="secondary" :disabled="loading || page === 1" @click="changePage(page - 1)">上一页</ProButton>
          <span>{{ page }} / {{ totalPages }}</span>
          <ProButton tone="secondary" :disabled="loading || page === totalPages" @click="changePage(page + 1)">下一页</ProButton>
        </div>
      </div>
    </div>
    <ProModal :open="Boolean(detail)" title="商品详细信息" @close="detail = null">
      <section v-if="detail" class="catalog-detail">
        <ProfileImage :src="detail.imageUrl" :alt="detail.name" />
        <div>
          <span class="pill">{{ statusLabel(detail) }}</span>
          <h2>{{ detail.name }}</h2>
          <p v-if="detail.description">{{ detail.description }}</p>
          <div class="product-price">¥{{ money(detail.price) }}</div>
          <p>{{ dateLabel }}时间：{{ date(detail.saleStartAt) }}</p>
          <p>剩余库存：{{ detail.remainingQuantity }} 件<span v-if="!market"> / 共 {{ detail.totalQuantity }} 件</span></p>
          <RouterLink v-if="canBuy(detail)" class="button button-primary" :to="checkout(detail)">{{ buyLabel }} →</RouterLink>
        </div>
      </section>
    </ProModal>
  </div>
</template>

<script setup>
import ProfileImage from '../../components/ProfileImage.vue'
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { storefront } from '../../services/api'
import { saleDelay, useSaleRefresh } from '../../services/useSaleRefresh'
import Feedback from '../../components/Feedback.vue'
import ProButton from '../../components/ProButton.vue'
import ProForm from '../../components/ProForm.vue'
import ProInput from '../../components/ProInput.vue'
import ProLoading from '../../components/ProLoading.vue'
import ProModal from '../../components/ProModal.vue'
import ProSelect from '../../components/ProSelect.vue'
import SpotlightCard from '../../components/SpotlightCard.vue'

const { market } = defineProps({ market: Boolean })
const dateLabel = market ? '上架' : '开抢'
const buyLabel = market ? '查看并购买' : '立即抢购'
const bounds = [{ key: 'from', label: dateLabel + '日期从' }, { key: 'to', label: dateLabel + '日期至' }]
const statuses = [{ value: '', label: '全部状态' }, ...(market
  ? [{ value: 'LISTED', label: '在售' }]
  : [{ value: 'ON_SALE', label: '正在开抢' }, { value: 'SCHEDULED', label: '即将开抢' }, { value: 'SOLD_OUT', label: '已售罄' }])]
const defaults = { name: '', status: '', minPrice: '', maxPrice: '', from: '', to: '' }
let applied = history.state?.filters || {}
const draft = reactive({ ...defaults, ...applied })
const products = ref([]), detail = ref(null), loading = ref(false), error = ref('')
const page = ref(history.state?.catalogPage || 1)
const totalPages = ref(1), totalElements = ref(0)
let request = 0, refreshTimer, nextStart
function statusLabel(item) { return statuses.find(option => option.value === item.saleStatus)?.label }
function canBuy(item) { return item.remainingQuantity > 0 && ['ON_SALE', 'LISTED'].includes(item.saleStatus) }
function checkout(item) { return { path: market ? '/user/market-checkout' : '/user/checkout', state: { productId: item.id } } }
function money(value) { return Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }
function date(value) { return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '—' }
function resetDraft() { Object.assign(draft, defaults); error.value = '' }
function queryProducts() {
  const { minPrice, maxPrice, from, to } = draft
  if (minPrice && maxPrice && Number(minPrice) > Number(maxPrice)) return error.value = '最低价格不能高于最高价格'
  if (from && to && from > to) return error.value = '开始时间不能晚于结束时间'
  applied = Object.fromEntries(Object.entries(draft).filter(([, v]) => v.trim()))
  changePage(1)
}
function changePage(value) {
  page.value = value
  history.replaceState({ ...history.state, filters: applied, catalogPage: value }, '')
  load()
  window.scrollTo(0, 0)
}
function applyMenuFilter(filters = {}) {
  Object.assign(draft, defaults, filters)
  applied = Object.fromEntries(Object.entries(draft).filter(([, value]) => value.trim()))
  changePage(1)
}
if (!market) useSaleRefresh(
  () => !loading.value,
  signal => load(true, signal),
  () => saleDelay(products.value.some(p => p.saleStatus === 'ON_SALE'), nextStart),
)
async function load(background = false, signal) {
  const id = ++request
  clearTimeout(refreshTimer)
  if (!background) loading.value = true
  const { name, status, minPrice, maxPrice, from, to } = applied
  try {
    const result = await storefront({ name, status, minPrice, maxPrice,
      saleStartFrom: from && from + 'T00:00', saleStartTo: to && to + 'T23:00' }, page.value, market, signal)
    if (id !== request || signal?.aborted) return
    if (!result.items.length && page.value > 1) return changePage(Math.max(1, result.totalPages))
    products.value = market ? result.items.map(item => ({
      ...item, name: item.productName, price: item.listingPrice, saleStatus: item.status,
      remainingQuantity: item.quantity, saleStartAt: item.listedAt,
    })) : result.items
    if (detail.value) detail.value = products.value.find(p => p.id === detail.value.id)
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
    if (!background) error.value = ''
    nextStart = result.nextStart
    if (market) scheduleRefresh(saleDelay(false, nextStart))
  } catch (e) {
    if (id !== request || signal?.aborted) return
    if (!background) error.value = e.message
    if (market) scheduleRefresh(30000)
  } finally { if (id === request) loading.value = false }
}
function scheduleRefresh(delay) {
  refreshTimer = setTimeout(() => document.hidden ? scheduleRefresh(30000) : load(true), delay)
}
onMounted(() => {
  load()
  window.addEventListener('snapbuy:catalog-filter', onCatalogFilter)
})
function onCatalogFilter(event) { applyMenuFilter(event.detail) }
onUnmounted(() => {
  request++
  clearTimeout(refreshTimer)
  window.removeEventListener('snapbuy:catalog-filter', onCatalogFilter)
})
</script>

<style scoped>
.market-product-image { background: #eaf0f8; }
.market-product-image :deep(.el-image__wrapper),
.market-product-image :deep(.el-image__inner) { background-color: #eaf0f8; }
.market-product-image :deep(.el-image__inner) { transition: none; }
</style>

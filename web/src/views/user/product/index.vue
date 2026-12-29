<template>
  <div class="storefront-section">
    <ProForm v-show="showSearch" class="storefront-filters" @submit="handleQuery">
      <ProInput clearable v-model="queryParams.name" label="商品名称" placeholder="输入商品名称" />
      <ProSelect clearable v-model="queryParams.status" label="商品状态" :options="statuses" />
      <div class="price-range">
        <span>商品价格：</span>
        <ProInput
          v-model="queryParams.minPrice"
          aria-label="最低价格"
          type="number"
          min="0"
          step="0.01"
          placeholder="最低价"
        />
        <span>至</span>
        <ProInput
          v-model="queryParams.maxPrice"
          aria-label="最高价格"
          type="number"
          min="0"
          step="0.01"
          placeholder="最高价"
        />
      </div>
      <ProInput
        v-for="bound in bounds"
        :key="bound.key"
        v-model="queryParams[bound.key]"
        class="date-range"
        :label="bound.label"
        type="date"
        placeholder="请选择时间"
      />
      <div class="storefront-filter-actions">
        <ProButton type="submit" :disabled="loading">查询</ProButton>
        <ProButton tone="secondary" :disabled="loading" @click="resetQuery">重置</ProButton>
      </div>
    </ProForm>
    <Feedback :message="error" :error="Boolean(error)" />
    <RightToolbar v-model:show-search="showSearch" :disabled="loading" @refresh="getList()" />
    <div class="storefront-results">
      <div v-if="pending || products.length" class="product-grid" :aria-busy="loading">
        <SpotlightCard v-for="product in products" :key="product.id" as="article" class="product-card">
          <div class="product-image" :class="{ 'market-product-image': market }">
            <ProfileImage :src="product.imageUrl" :alt="product.name" loading="lazy" decoding="async" />
            <span class="product-badge">{{ statusLabel(product) }}</span>
          </div>
          <div class="product-info">
            <h3 class="product-title">
              <ProButton tone="plain" class="product-trigger" @click="detail = product">{{ product.name }}</ProButton>
            </h3>
            <p class="product-desc">{{ product.description || '点击查看商品详情' }}</p>
            <div class="product-price">
              <small>¥</small>
              {{ money(product.price) }}
            </div>
            <div class="stock-caption">
              <span>剩余 {{ product.remainingQuantity }} 件</span>
              <span v-if="!market">共 {{ product.totalQuantity }} 件</span>
            </div>
            <progress
              v-if="!market"
              class="stock-track"
              :value="product.remainingQuantity"
              :max="product.totalQuantity"
              aria-label="库存余量"
            ></progress>
            <div class="product-card-bottom">
              <span class="sale-status">{{ dateLabel }} {{ dateTime(product.saleStartAt) }}</span>
              <ProButton v-if="canBuy(product)" :disabled="loading" :to="checkout(product)">
                {{ buyLabel }} →
              </ProButton>
              <ProButton v-else tone="secondary" disabled>{{ statusLabel(product) }}</ProButton>
            </div>
          </div>
        </SpotlightCard>
      </div>
      <div v-else-if="!error" class="empty-state">没有符合条件的商品。</div>
      <Pagination :page="page" :size="6" :total="totalElements" fixed-size :loading="loading" @update:page="changePage" />
    </div>
    <ProModal :open="Boolean(detail)" title="商品详细信息" @close="detail = null">
      <section v-if="detail" class="catalog-detail">
        <ProfileImage fit="contain" :src="detail.imageUrl" :alt="detail.name" />
        <div>
          <span class="pill">{{ statusLabel(detail) }}</span>
          <h2>{{ detail.name }}</h2>
          <p v-if="detail.description">{{ detail.description }}</p>
          <div class="product-price">¥{{ money(detail.price) }}</div>
          <p>{{ dateLabel }}时间：{{ dateTime(detail.saleStartAt) }}</p>
          <p>
            剩余库存：{{ detail.remainingQuantity }} 件
            <span v-if="!market">/ 共 {{ detail.totalQuantity }} 件</span>
          </p>
          <ProButton v-if="canBuy(detail)" :disabled="loading" :to="checkout(detail)">
            {{ buyLabel }} →
          </ProButton>
        </div>
      </section>
    </ProModal>
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import RightToolbar from '@/components/RightToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { listProducts } from '@/api/user/product'
import { dateTime, displayMoney as money } from '@/utils/format'
import { saleDelay, useSaleRefresh } from '@/composables/useSaleRefresh'
import ProfileImage from '@/components/ProfileImage.vue'
import Feedback from '@/components/Feedback.vue'
import ProButton from '@/components/ProButton.vue'
import ProForm from '@/components/ProForm.vue'
import ProInput from '@/components/ProInput.vue'
import ProModal from '@/components/ProModal.vue'
import ProSelect from '@/components/ProSelect.vue'
import SpotlightCard from '@/components/SpotlightCard.vue'

defineOptions({ name: 'Product' })

const { market } = defineProps({ market: Boolean })
const dateLabel = market ? '上架' : '开抢'
const buyLabel = market ? '查看并购买' : '立即抢购'
const bounds = [
  { key: 'from', label: dateLabel + '日期从' },
  { key: 'to', label: dateLabel + '日期至' }
]
const statuses = [
  ...(market
    ? [{ value: 2, label: '在售' }]
    : [
        { value: 2, label: '正在开抢' },
        { value: 1, label: '即将开抢' },
        { value: 3, label: '已售罄' }
      ])
]
const defaults = { name: '', status: '', minPrice: '', maxPrice: '', from: '', to: '' }
let applied = history.state?.filters || {}
const showSearch = ref(true)
const queryParams = reactive({ ...defaults, ...applied })
const page = ref(history.state?.catalogPage || 1)
const catalog = market ? 'market' : 'products'
const { loading, pending, cached, remember } = useUserPage(catalog, () => [page.value, applied])
const products = ref(cached?.items ?? []),
  detail = ref(null),
  error = ref('')
const totalElements = ref(cached?.totalElements ?? 0)
let request = 0,
  refreshTimer,
  nextStart

function statusLabel(item) {
  return statuses.find((option) => option.value === item.saleStatus)?.label
}

function canBuy(item) {
  return item.remainingQuantity > 0 && item.saleStatus === 2
}

function checkout(item) {
  return { path: market ? '/user/market-checkout' : '/user/checkout', state: { productId: item.id } }
}

function resetQuery() {
  Object.assign(queryParams, defaults)
  error.value = ''
  handleQuery()
}

function handleQuery() {
  const { minPrice, maxPrice, from, to } = queryParams
  if (minPrice && maxPrice && Number(minPrice) > Number(maxPrice)) {
    error.value = '最低价格不能高于最高价格'
    return
  }
  if (from && to && from > to) {
    error.value = '开始时间不能晚于结束时间'
    return
  }
  applied = Object.fromEntries(Object.entries(queryParams).filter(([, v]) => String(v ?? '').trim()))
  changePage(1)
}

function changePage(value) {
  page.value = value
  history.replaceState({ ...history.state, filters: applied, catalogPage: value }, '')
  getList()
  window.scrollTo(0, 0)
}

function applyMenuFilter(filters = {}) {
  Object.assign(queryParams, defaults, filters)
  handleQuery()
}

if (!market) {
  useSaleRefresh(
    () => !loading.value,
    (signal) => getList(true, signal),
    () =>
      saleDelay(
        products.value.some((p) => p.saleStatus === 2),
        nextStart
      )
  )
}

async function getList(background = false, signal) {
  const id = ++request
  clearTimeout(refreshTimer)
  if (!background) loading.value = true
  const { name, status, minPrice, maxPrice, from, to } = applied
  try {
    const result = await listProducts(
      { name, status, minPrice, maxPrice, saleStartFrom: from && from + 'T00:00', saleStartTo: to && to + 'T23:00' },
      page.value,
      market,
      signal
    )
    if (id !== request || signal?.aborted) return
    if (!result.items.length && page.value > 1) return changePage(Math.max(1, result.totalPages))
    products.value = market
      ? result.items.map((item) => ({
          ...item,
          name: item.productName,
          price: item.listingPrice,
          saleStatus: item.status,
          remainingQuantity: item.quantity,
          saleStartAt: item.listedAt
        }))
      : result.items
    if (detail.value) detail.value = products.value.find((p) => p.id === detail.value.id)
    totalElements.value = result.totalElements
    remember({ items: products.value, totalElements: result.totalElements })
    if (!background) error.value = ''
    nextStart = result.nextStart
    if (market) scheduleRefresh(saleDelay(false, nextStart))
  } catch (e) {
    if (id !== request || signal?.aborted) return
    if (!background) {
      products.value = []
      totalElements.value = 0
      detail.value = null
      remember(null)
      error.value = e.message
    }
    if (market) scheduleRefresh(30000)
  } finally {
    if (id === request) loading.value = false
  }
}

function scheduleRefresh(delay) {
  refreshTimer = setTimeout(() => (document.hidden ? scheduleRefresh(30000) : getList(true)), delay)
}

onMounted(() => {
  getList()
  window.addEventListener('snapbuy:catalog-filter', onCatalogFilter)
})

function onCatalogFilter(event) {
  applyMenuFilter(event.detail)
}

onUnmounted(() => {
  request++
  clearTimeout(refreshTimer)
  window.removeEventListener('snapbuy:catalog-filter', onCatalogFilter)
})
</script>

<template>
  <div class="storefront-section warehouse-page">
    <ProForm class="storefront-filters" @submit="query">
      <ProInput v-model="draft.name" label="商品名称" placeholder="输入商品名称" />
      <ProSelect v-model="draft.status" label="商品状态" :options="statusOptions" />
      <ProInput v-model="draft.from" class="date-range" label="入库时间从" type="date" placeholder="请选择时间" />
      <ProInput v-model="draft.to" class="date-range" label="入库时间至" type="date" placeholder="请选择时间" />
      <div class="storefront-filter-actions"><ProButton type="submit" :loading="loading">查询</ProButton><ProButton tone="secondary" @click="reset">重置</ProButton></div>
    </ProForm>
    <Feedback :message="error" :error="Boolean(error)" />
    <ProLoading v-if="loading && !items.length" />
    <DataList v-else-if="items.length" label="我的仓库" :columns="columns" :items="items" :loading="loading" :paginate="false" :action-width="184" empty="没有符合条件的库存。">
      <template #imageUrl="{ item }"><ProButton tone="plain" class="table-detail-link" @click="detail = item"><ProfileImage class="data-list-image" :src="item.imageUrl" :alt="item.productName" /></ProButton></template>
      <template #productName="{ item }"><ProButton tone="plain" class="table-detail-link" @click="detail = item">{{ item.productName }}</ProButton></template>
      <template #actions="{ item }">
        <ProButton tone="secondary" @click="detail = item">详情</ProButton>
        <ProButton v-if="item.status === 'OWNED'" @click="startListing(item)">上架</ProButton>
        <ProButton v-else-if="item.status === 'LISTED'" tone="outline" @click="unlist(item)">下架</ProButton>
      </template>
    </DataList>
    <div v-else-if="!error" class="empty-state">没有符合条件的库存。</div>
    <div v-if="totalElements" class="storefront-pagination"><span>共 {{ totalElements }} 件库存</span><div><ProButton tone="secondary" :disabled="loading || page === 1" @click="changePage(page - 1)">上一页</ProButton><span>{{ page }} / {{ totalPages }}</span><ProButton tone="secondary" :disabled="loading || page === totalPages" @click="changePage(page + 1)">下一页</ProButton></div></div>

    <ProModal :open="Boolean(detail)" title="商品详细信息" @close="detail = null">
      <section v-if="detail" class="catalog-detail">
        <ProfileImage :src="detail.imageUrl" :alt="detail.productName" />
        <div>
          <span class="pill">{{ statusLabel(detail) }}</span>
          <h2>{{ detail.productName }}</h2>
          <p>来源：{{ sourceLabel(detail.sourceType) }}</p>
          <p>卖家昵称：{{ detail.sellerNickname || '—' }}</p>
          <p>卖家手机号：{{ detail.sellerPhone || '—' }}</p>
          <p>购入价：¥{{ money(detail.purchasePrice) }}</p>
          <p>库存数量：{{ detail.quantity }} 件</p>
          <p>入库时间：{{ dateTime(detail.createdAt) }}</p>
          <p>上架时间：{{ detail.listedAt ? dateTime(detail.listedAt) : '未上架' }}</p>
        </div>
      </section>
    </ProModal>
    <ProModal :open="Boolean(listingItem)" title="上架商品" :busy="saving" @close="listingItem = null"><ProForm v-if="listingItem" class="listing-form" @submit="submitListing"><p>设置在售价和奖励类型；奖励只在该批库存首次售出后发放，上架或下架不会发奖励。</p><div class="quantity-stepper"><ProButton tone="secondary" aria-label="减少上架数量" :disabled="saving || listingQuantity <= 1" @click="listingQuantity--">−</ProButton><ProInput v-model="listingQuantity" label="上架数量" type="number" min="1" step="1" :max="listingItem.quantity" :disabled="saving" /><ProButton tone="secondary" aria-label="增加上架数量" :disabled="saving || listingQuantity >= listingItem.quantity" @click="listingQuantity++">＋</ProButton></div><ProInput v-model="listingPrice" label="在售价（元）" type="number" min="0.01" step="0.01" required /><ProSelect v-model="rewardType" label="售出奖励类型" :options="rewardOptions" /><Feedback :message="listingError" :error="Boolean(listingError)" /><div class="admin-modal-actions"><ProButton type="submit" :loading="saving">确认上架</ProButton><ProButton tone="secondary" @click="listingItem = null">取消</ProButton></div></ProForm></ProModal>
  </div>
</template>

<script setup>
import ProfileImage from '../../components/ProfileImage.vue'
import { onMounted, reactive, ref } from 'vue'
import { api } from '../../services/api'
import { notify } from '../../services/notify'
import Feedback from '../../components/Feedback.vue'
import ProButton from '../../components/ProButton.vue'
import ProForm from '../../components/ProForm.vue'
import ProInput from '../../components/ProInput.vue'
import ProLoading from '../../components/ProLoading.vue'
import ProModal from '../../components/ProModal.vue'
import ProSelect from '../../components/ProSelect.vue'
import DataList from '../../components/DataList.vue'

const defaults = { name: '', status: '', from: '', to: '' }
const draft = reactive({ ...defaults }), applied = reactive({ ...defaults })
const statusOptions = [{ value: '', label: '全部状态' }, { value: 'OWNED', label: '在库' }, { value: 'LISTED', label: '闲置在售' }]
const items = ref([]), detail = ref(null), loading = ref(false), error = ref('')
const page = ref(1), totalPages = ref(1), totalElements = ref(0)
const listingItem = ref(null), listingPrice = ref(''), listingQuantity = ref(1), rewardType = ref('POINTS')
const saving = ref(false), listingError = ref('')
const rewardOptions = [{ value: 'POINTS', label: '发放等值积分' }, { value: 'COUPON', label: '发放等值优惠券' }]
const columns = [
  { key: 'imageUrl', label: '图片', image: true },
  { key: 'productName', label: '商品名称', minWidth: 184 },
  { key: 'sourceType', label: '来源', format: sourceLabel },
  { key: 'sellerNickname', label: '卖家昵称', minWidth: 120 },
  { key: 'purchasePrice', label: '购入价', format: value => '¥' + money(value) },
  { key: 'quantity', label: '数量' },
  { key: 'status', label: '状态', tag: true, format: (_, item) => statusLabel(item) },
  { key: 'createdAt', label: '入库时间', minWidth: 180, format: dateTime },
  { key: 'listedAt', label: '上架时间', minWidth: 180, format: (value, item) => item.status === 'LISTED' && value ? dateTime(value) : '—' },
]

onMounted(() => load())
function sourceLabel(type) { return ({ FLASH_SALE: '平台抢购', MARKETPLACE: '购买闲置', TRANSFER: '转移库存' })[type] || '—' }
function statusLabel(item) { return item.status === 'LISTED' && item.online ? '闲置在售' : '在库' }
function money(value) { return Number(value || 0).toFixed(2) }
function dateTime(value) { return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '—' }
function query() { if (draft.from && draft.to && draft.from > draft.to) { error.value = '入库开始时间不能晚于结束时间'; return }; Object.assign(applied, draft); changePage(1) }
function reset() { Object.assign(draft, defaults); error.value = '' }
function changePage(value) { page.value = value; load() }
async function load() {
  loading.value = true
  try {
    const result = await api('/user/warehouse', { name: applied.name, status: applied.status, createdFrom: applied.from ? applied.from + 'T00:00:00' : null, createdTo: applied.to ? applied.to + 'T23:59:59' : null, page: page.value, size: 6 })
    items.value = result.items; totalPages.value = result.totalPages || 1; totalElements.value = result.totalElements; error.value = ''
    if (!items.value.length && page.value > 1) changePage(Math.max(1, totalPages.value))
  } catch (e) { error.value = e.message } finally { loading.value = false }
}
function startListing(item) { listingItem.value = item; listingPrice.value = money(item.purchasePrice); listingQuantity.value = 1; listingError.value = '' }
async function submitListing() {
  if (!listingItem.value || saving.value) return
  saving.value = true; listingError.value = ''
  try {
    await api('/user/inventory/list', { id: listingItem.value.id, data: { price: Number(listingPrice.value), rewardType: rewardType.value, quantity: Number(listingQuantity.value) } })
    listingItem.value = null
    notify('商品已上架。')
    await load()
  }
  catch (e) { listingError.value = e.message } finally { saving.value = false }
}
async function unlist(item) { try { await api('/user/inventory/unlist', { id: item.id }); notify('商品已下架。'); await load() } catch (e) { error.value = e.message } }
</script>

<style scoped>
.listing-form { display: grid; gap: 12px; }
.listing-form > p { margin: 0; color: var(--muted); line-height: 1.6; }
</style>

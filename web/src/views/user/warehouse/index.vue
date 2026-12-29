<template>
  <div class="storefront-section warehouse-page">
    <ProForm v-show="showSearch" class="storefront-filters" @submit="handleQuery">
      <ProInput clearable v-model="queryParams.name" label="商品名称" placeholder="输入商品名称" />
      <ProSelect clearable v-model="queryParams.status" label="商品状态" :options="statusOptions" />
      <ProInput clearable v-model="queryParams.from" class="date-range" label="入库时间从" type="date" placeholder="请选择时间" />
      <ProInput clearable v-model="queryParams.to" class="date-range" label="入库时间至" type="date" placeholder="请选择时间" />
      <div class="storefront-filter-actions">
        <ProButton type="submit" :disabled="loading">查询</ProButton>
        <ProButton tone="secondary" :disabled="loading" @click="resetQuery">重置</ProButton>
      </div>
    </ProForm>
    <Feedback :message="error" :error="Boolean(error)" />
    <DataList
      v-model:show-search="showSearch"
      :refresh="getList"
      label="我的仓库"
      :columns="columns"
      :items="items"
      :loading="loading"
      :mask="false"
      :paginate="false"
      :action-width="184"
      :empty="error || pending ? '' : '没有符合条件的库存。'"
    >
      <template #imageUrl="{ item }">
        <ProButton tone="plain" class="table-detail-link" :disabled="loading" @click="detail = item">
          <ProfileImage class="data-list-image" :src="item.imageUrl" :alt="item.productName" />
        </ProButton>
      </template>
      <template #productName="{ item }">
        <ProButton tone="plain" class="table-detail-link" :disabled="loading" @click="detail = item">{{ item.productName }}</ProButton>
      </template>
      <template #actions="{ item }">
        <ProButton tone="secondary" :disabled="loading" @click="detail = item">详情</ProButton>
        <ProButton v-if="item.status === 1" :disabled="loading" @click="startListing(item)">上架</ProButton>
        <ProButton tone="outline" v-else-if="item.status === 2 && item.online" :disabled="loading" @click="unlist(item)">下架</ProButton>
      </template>
    </DataList>
    <Pagination :page="page" :size="6" :total="totalElements" fixed-size :loading="loading" @update:page="changePage" />

    <ProModal :open="Boolean(detail)" title="商品详细信息" @close="detail = null">
      <section v-if="detail" class="catalog-detail">
        <ProfileImage fit="contain" :src="detail.imageUrl" :alt="detail.productName" />
        <div>
          <span class="pill">{{ stockLabel(detail) }}</span>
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
    <ProModal :open="Boolean(listingItem)" title="上架商品" :busy="saving" @close="listingItem = null">
      <ProForm v-if="listingItem" class="listing-form" @submit="submitListing">
        <p>设置在售价和奖励类型；奖励只在该批库存首次售出后发放，上架或下架不会发奖励。</p>
        <div class="quantity-stepper">
          <ProButton
            tone="secondary"
            aria-label="减少上架数量"
            :disabled="saving || listingQuantity <= 1"
            @click="listingQuantity--"
          >
            −
          </ProButton>
          <ProInput
            v-model="listingQuantity"
            label="上架数量"
            type="number"
            min="1"
            step="1"
            :max="listingItem.quantity"
            :disabled="saving"
          />
          <ProButton
            tone="secondary"
            aria-label="增加上架数量"
            :disabled="saving || listingQuantity >= listingItem.quantity"
            @click="listingQuantity++"
          >
            ＋
          </ProButton>
        </div>
        <ProInput v-model="listingPrice" label="在售价（元）" type="number" min="0.01" step="0.01" required />
        <ProSelect v-model="rewardType" label="售出奖励类型" :options="rewardOptions" />
        <Feedback :message="listingError" :error="Boolean(listingError)" />
        <div class="admin-modal-actions">
          <ProButton type="submit" :loading="saving">确认上架</ProButton>
          <ProButton tone="secondary" :disabled="saving" @click="listingItem = null">取消</ProButton>
        </div>
      </ProForm>
    </ProModal>
  </div>
</template>

<script setup>
import { stockLabel } from '@/utils/stock'
import { useUserPage } from '@/composables/useUserPage'
import Pagination from '@/components/Pagination.vue'
import { onMounted, reactive, ref } from 'vue'
import { listWarehouse, listInventory, unlistInventory } from '@/api/user/warehouse'
import { money, dateTime } from '@/utils/format'
import { confirmAction, notify } from '@/plugins/notify'
import ProfileImage from '@/components/ProfileImage.vue'
import Feedback from '@/components/Feedback.vue'
import ProButton from '@/components/ProButton.vue'
import ProForm from '@/components/ProForm.vue'
import ProInput from '@/components/ProInput.vue'
import ProModal from '@/components/ProModal.vue'
import ProSelect from '@/components/ProSelect.vue'
import DataList from '@/components/DataList.vue'

defineOptions({ name: 'Warehouse' })

const defaults = { name: '', status: '', from: '', to: '' }
const showSearch = ref(true)
const queryParams = reactive({ ...defaults }),
  applied = reactive({ ...defaults })
const statusOptions = [
  { value: 1, label: '在库' },
  { value: 2, label: '闲置在售' }
]
const page = ref(1)
const { loading, pending, cached, remember, invalidate } = useUserPage('warehouse', () => [page.value, applied])
const items = ref(cached?.items ?? []),
  detail = ref(null),
  error = ref('')
const totalElements = ref(cached?.totalElements ?? 0)
let request = 0
const listingItem = ref(null),
  listingPrice = ref(''),
  listingQuantity = ref(1),
  rewardType = ref(1)
const saving = ref(false),
  listingError = ref('')
const rewardOptions = [
  { value: 1, label: '发放等值积分' },
  { value: 2, label: '发放等值优惠券' }
]
const columns = [
  { key: 'imageUrl', label: '图片', image: true },
  { key: 'productName', label: '商品名称', minWidth: 184 },
  { key: 'sourceType', label: '来源', format: sourceLabel },
  { key: 'sellerNickname', label: '卖家昵称', minWidth: 120 },
  { key: 'purchasePrice', label: '购入价', format: (value) => '¥' + money(value) },
  { key: 'quantity', label: '数量' },
  { key: 'status', label: '状态', tag: true, format: (_, item) => stockLabel(item) },
  { key: 'createdAt', label: '入库时间', minWidth: 180, format: dateTime },
  {
    key: 'listedAt',
    label: '上架时间',
    minWidth: 180,
    format: (value, item) => (item.status === 2 && value ? dateTime(value) : '—')
  }
]

onMounted(() => getList())

function sourceLabel(type) {
  return { 1: '平台抢购', 2: '购买闲置', 3: '转移库存' }[type] || '—'
}


function handleQuery() {
  if (queryParams.from && queryParams.to && queryParams.from > queryParams.to) {
    error.value = '入库开始时间不能晚于结束时间'
    return
  }
  Object.assign(applied, queryParams)
  changePage(1)
}

function resetQuery() {
  Object.assign(queryParams, defaults)
  error.value = ''
  handleQuery()
}

function changePage(value) {
  page.value = value
  getList()
}

async function getList() {
  const id = ++request
  loading.value = true
  try {
    const result = await listWarehouse({
      name: applied.name,
      status: applied.status || null,
      createdFrom: applied.from ? applied.from + 'T00:00:00' : null,
      createdTo: applied.to ? applied.to + 'T23:59:59.999999' : null,
      page: page.value,
      size: 6
    })
    if (id !== request) return
    if (!result.items.length && page.value > 1) return changePage(Math.max(1, result.totalPages || 1))
    items.value = result.items
    totalElements.value = result.totalElements
    error.value = ''
    remember({
      items: result.items.map(({ sellerPhone, ...row }) => row),
      totalElements: result.totalElements
    })
  } catch (e) {
    if (id !== request) return
    items.value = []
    totalElements.value = 0
    remember(null)
    error.value = e.message
  } finally {
    if (id === request) loading.value = false
  }
}

function startListing(item) {
  listingItem.value = item
  listingPrice.value = money(item.purchasePrice)
  listingQuantity.value = 1
  listingError.value = ''
}

async function submitListing() {
  if (!listingItem.value || saving.value) return
  saving.value = true
  listingError.value = ''
  try {
    await listInventory(listingItem.value.id, {
      price: Number(listingPrice.value),
      rewardType: rewardType.value,
      quantity: Number(listingQuantity.value)
    })
    listingItem.value = null
    notify('商品已上架。')
    invalidate('warehouse', 'market')
    await getList()
  } catch (e) {
    listingError.value = e.message
  } finally {
    saving.value = false
  }
}

async function unlist(item) {
  if (!(await confirmAction('确定下架「' + item.productName + '」吗？'))) return
  try {
    await unlistInventory(item.id)
    notify('商品已下架。')
    invalidate('warehouse', 'market')
    await getList()
  } catch (e) {
    error.value = e.message
  }
}
</script>

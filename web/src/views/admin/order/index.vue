<template>
  <Feedback :message="error" :error="Boolean(error)" />
  <section class="admin-panel">
    <div class="admin-panel-head">
      <div>
        <h2>全部订单</h2>
        <p>按下单时间倒序显示所有用户的抢购与闲置交易订单</p>
      </div>
    </div>
    <ProForm v-show="showSearch" class="admin-panel-toolbar" @submit="handleQuery">
      <ProInput clearable v-model="queryParams.orderId" label="订单编号" placeholder="输入订单编号" />
      <ProSelect clearable v-model="queryParams.orderType" label="订单类型" :options="orderTypeOptions" />
      <ProInput clearable v-model="queryParams.productName" label="商品名称" placeholder="输入商品名称" />
      <ProInput clearable v-model="queryParams.sellerNickname" label="卖家昵称" placeholder="输入卖家昵称" />
      <div class="admin-toolbar-actions">
        <ProButton type="submit" :loading="loading">查询</ProButton>
        <ProButton tone="secondary" :disabled="loading" @click="resetQuery">重置</ProButton>
      </div>
    </ProForm>
    <DataList
      :paginate="false"
      v-model:show-search="showSearch"
      :refresh="getList"
      label="全部订单"
      :query-key="queryKey"
      :columns="orderColumns"
      :items="orders"
      :loading="loading"
      :empty="error ? '' : '暂无订单记录'"
    >
      <template #orderType="{ item }">
        <span class="table-tag">{{ orderTypeName(item.orderType) }}</span>
      </template>
      <template #amount="{ item }">
        <span>¥{{ money(item.amount) }}</span>
      </template>
      <template #pointsDiscount="{ item }">
        <span>¥{{ money(item.pointsDiscount) }}</span>
      </template>
      <template #couponDiscount="{ item }">
        <span>¥{{ money(item.couponDiscount) }}</span>
      </template>
      <template #simulatedPaid="{ item }">
        <strong>¥{{ money(item.simulatedPaid) }}</strong>
      </template>
      <template #actions="{ item }"><ProButton tone="secondary" @click="orderDetail = item">详情</ProButton></template>
    </DataList>
    <Pagination :page="page" :size="size" :total="total" :loading="loading"
      @update:page="changePage" @update:size="changeSize" />
  </section>
  <ProModal :open="Boolean(orderDetail)" title="订单详情" compact @close="orderDetail = null">
    <div v-if="orderDetail" class="log-detail">
      <ProfileImage
        class="admin-order-detail-image"
        :src="orderDetail.imageUrl"
        :alt="orderDetail.productName"
        fit="contain"
      />
      <strong>订单 #{{ orderDetail.id }} · {{ orderTypeName(orderDetail.orderType) }}</strong>
      <p>商品：{{ orderDetail.productName }}　数量：{{ orderDetail.quantity }}</p>
      <p>买家：{{ orderDetail.buyerNickname }}（手机号：{{ orderDetail.buyerPhone }}）</p>
      <p>卖家：{{ orderDetail.sellerNickname }}（手机号：{{ orderDetail.sellerPhone }}）</p>
      <p>商品金额：¥{{ money(orderDetail.amount) }}　积分抵扣：¥{{ money(orderDetail.pointsDiscount) }}</p>
      <p>优惠券抵扣：¥{{ money(orderDetail.couponDiscount) }}　模拟实付：¥{{ money(orderDetail.simulatedPaid) }}</p>
      <p>下单时间：{{ dateTime(orderDetail.createdAt) }}</p>
    </div>
  </ProModal>
</template>

<script setup>
import ProForm from '@/components/ProForm.vue'
import { onMounted, reactive, ref } from 'vue'
import { listOrders } from '@/api/admin/order'
import { dateTime, money, orderTypeName } from '@/utils/format'
import ProInput from '@/components/ProInput.vue'
import ProButton from '@/components/ProButton.vue'
import ProfileImage from '@/components/ProfileImage.vue'
import ProModal from '@/components/ProModal.vue'
import ProSelect from '@/components/ProSelect.vue'
import Feedback from '@/components/Feedback.vue'
import Pagination from '@/components/Pagination.vue'
import DataList from '@/components/DataList.vue'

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

defineOptions({ name: 'AdminOrder' })

const loading = ref(true)
const error = ref('')
const orders = ref([])
const total = ref(0)
const queryKey = ref(0)
const orderDetail = ref(null)
const defaultOrderFilter = { orderId: '', orderType: '', productName: '', sellerNickname: '' }
const showSearch = ref(true)
const queryParams = reactive({ ...defaultOrderFilter })
let applied = { ...defaultOrderFilter }
const orderTypeOptions = [
  { label: '限时抢购', value: 1 },
  { label: '闲置交易', value: 2 },
  { label: '历史库存', value: 99 }
]
const orderColumns = [
  { key: 'orderType', label: '订单类型', minWidth: 110 },
  { key: 'id', label: '订单编号', minWidth: 190 },
  { key: 'buyerNickname', label: '买家昵称', minWidth: 120 },
  { key: 'sellerNickname', label: '卖家昵称', minWidth: 120 },
  { key: 'imageUrl', label: '商品图片', image: true, minWidth: 96 },
  { key: 'productName', label: '商品名称', minWidth: 170 },
  { key: 'quantity', label: '数量' },
  { key: 'amount', label: '商品金额' },
  { key: 'pointsDiscount', label: '积分抵扣' },
  { key: 'couponDiscount', label: '优惠券抵扣' },
  { key: 'simulatedPaid', label: '模拟实付' },
  { key: 'createdAt', label: '下单时间', minWidth: 180, format: dateTime }
]

async function getList(query = applied) {
  const request = ++version
  loading.value = true
  error.value = ''
  try {
    const result = await listOrders({ ...query, orderType: query.orderType || null, page: page.value, size: size.value })
    if (request !== version) return
    total.value = result.totalElements
    orders.value = result.items
    if (query !== applied) queryKey.value++
    applied = query
  } catch (e) {
    if (request !== version) return
    total.value = 0
    orders.value = []
    error.value = e.message
  } finally {
    if (request === version) loading.value = false
  }
}

function handleQuery() {
  page.value = 1
  getList({ ...queryParams })
}

function resetQuery() {
  Object.assign(queryParams, defaultOrderFilter)
  handleQuery()
}

onMounted(getList)
</script>

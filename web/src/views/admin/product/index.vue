<template>
  <Feedback :message="error" :error="Boolean(error)" />
  <section class="admin-panel">
    <div class="admin-panel-head">
      <h2>商品列表</h2>
      <ProButton v-if="userStore.can('product:create')" @click="handleAdd">发布商品</ProButton>
    </div>
    <ProForm v-show="showSearch" class="admin-panel-toolbar" @submit="handleQuery">
      <ProInput clearable v-model="queryParams.name" label="商品名称" placeholder="输入商品名称" />
      <ProSelect clearable v-model="queryParams.status" label="商品状态" :options="productStatusOptions" />
      <ProSelect clearable v-model="queryParams.shelf" label="上下架" :options="productShelfOptions" />
      <div class="admin-toolbar-actions">
        <ProButton type="submit" :loading="loading">查询</ProButton>
        <ProButton tone="secondary" :disabled="loading" @click="resetQuery">重置</ProButton>
      </div>
    </ProForm>
    <DataList
      v-model:show-search="showSearch"
      :refresh="getList"
      class="product-table"
      label="商品列表"
      :columns="productColumns"
      :items="filteredProducts"
      :loading="loading"
      :query-key="queryKey"
      empty="没有符合条件的商品"
    >
      <template #name="{ item }">
        <ProButton tone="plain" class="table-detail-link" @click="showProduct(item)">{{ item.name }}</ProButton>
      </template>
      <template #imageUrl="{ item }">
        <ProButton tone="plain" class="table-detail-link" @click="showProduct(item)">
          <ProfileImage class="data-list-image" :src="item.imageUrl" :alt="item.name" />
        </ProButton>
      </template>
      <template #actions="{ item }">
        <ProButton tone="secondary" @click="showProduct(item)">详情</ProButton>
        <ProButton v-if="userStore.can('product:update')" tone="secondary" :disabled="item.saleStatus !== 1" @click="handleUpdate(item)">编辑</ProButton>
        <ProButton v-if="userStore.can('product:online')" tone="outline" @click="handleOnline(item, !item.online)">
          {{ item.online ? '下架' : '重新上架' }}
        </ProButton>
        <ProButton v-if="userStore.can('product:delete')" tone="danger" :disabled="item.saleStatus === 2" @click="handleDelete(item)">删除</ProButton>
      </template>
    </DataList>
  </section>
  <ProModal
    :open="productModalOpen"
    :title="productForm.id ? '编辑商品' : '发布商品'"
    :loading="saving"
    :busy="saving"
    @close="closeProductModal"
  >
    <Feedback :message="error" :error="Boolean(error)" />
    <ProForm :model="productForm" class="admin-form-grid admin-modal-form" @submit="submitForm">
      <ProInput v-model="productForm.name" prop="name" label="商品名称" placeholder="请输入商品名称" required />
      <ProImageUpload
        label="商品图片"
        :image-url="productForm.imageUrl"
        :file="productImageFile"
        @select="selectProductImage"
        @error="error = $event"
      />
      <ProInput v-model="productForm.price" prop="price" label="抢购价（元）" type="number" min="0.01" step="0.01" required />
      <ProInput v-model="productForm.quantity" prop="quantity" label="发布数量" type="number" min="1" step="1" required />
      <ProInput v-model="productForm.saleStartAt" prop="saleStartAt" label="开抢时间" type="datetime-local" required />
      <ProTextarea v-model="productForm.description" label="商品描述" placeholder="简单描述商品特点" />
      <ElCheckbox v-model="productForm.online" class="admin-online-toggle">发布后立即上架</ElCheckbox>
      <div class="admin-modal-actions">
        <ProButton type="submit" :loading="saving">{{ productForm.id ? '保存修改' : '确认发布' }}</ProButton>
        <ProButton tone="secondary" :disabled="saving" @click="closeProductModal">取消</ProButton>
      </div>
    </ProForm>
  </ProModal>

  <ProModal :open="productDetailOpen" title="商品详细信息" compact @close="closeProductDetail">
    <div v-if="productDetail" class="admin-product-detail">
      <ProfileImage :src="productDetail.imageUrl" :alt="productDetail.name" fit="contain" />
      <div class="admin-product-detail-grid">
        <span>商品 ID：{{ productDetail.id }}</span>
        <span>商品名称：{{ productDetail.name }}</span>
        <span>价格：¥{{ money(productDetail.price) }}</span>
        <span>总数量：{{ productDetail.totalQuantity }}</span>
        <span>剩余库存：{{ productDetail.remainingQuantity }}</span>
        <span>状态：{{ productStatus(productDetail) }}</span>
        <span>上下架：{{ productDetail.online ? '已上架' : '已下架' }}</span>
        <span>开抢时间：{{ dateTime(productDetail.saleStartAt) }}</span>
        <span>描述：{{ productDetail.description || '—' }}</span>
      </div>
      <div class="admin-modal-actions">
        <ProButton tone="secondary" @click="closeProductDetail">返回商品列表</ProButton>
      </div>
    </div>
  </ProModal>
  <AdminAction :action="action" @close="action = null" @saved="actionSaved" />
</template>

<script setup>
import useUserStore from '@/store/modules/user'
const userStore = useUserStore()
import { computed, onMounted, reactive, ref } from 'vue'
import { ElCheckbox } from 'element-plus'
import {
  listProducts,
  addProduct,
  updateProduct,
  delProduct,
  setProductOnline,
  uploadProductImage
} from '@/api/admin/product'
import { businessMinute, dateTime, money } from '@/utils/format'
import { confirmAction, notify } from '@/plugins/notify'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProTextarea from '@/components/ProTextarea.vue'
import ProButton from '@/components/ProButton.vue'
import ProfileImage from '@/components/ProfileImage.vue'
import ProImageUpload from '@/components/ProImageUpload.vue'
import ProModal from '@/components/ProModal.vue'
import ProSelect from '@/components/ProSelect.vue'
import Feedback from '@/components/Feedback.vue'
import DataList from '@/components/DataList.vue'
import AdminAction from '../components/AdminAction.vue'

defineOptions({ name: 'AdminProduct' })

const products = ref([])
const productForm = reactive(defaultForm())
const action = ref(null)
const queryKey = ref(0)
const productImageFile = ref(null),
  productModalOpen = ref(false),
  productDetailOpen = ref(false),
  productDetail = ref(null)
const loading = ref(false),
  saving = ref(false),
  error = ref('')
const defaultProduct = { name: '', status: '', shelf: '' }
const showSearch = ref(true)
const queryParams = reactive({ ...defaultProduct })
const productQuery = ref({ ...defaultProduct })
const productStatusOptions = [
  { label: '正在开抢', value: 2 },
  { label: '待开抢', value: 1 },
  { label: '已售罄', value: 3 },
  { label: '已下架', value: 4 }
]
const productShelfOptions = [
  { label: '已上架', value: 'online' },
  { label: '已下架', value: 'offline' }
]
const productColumns = [
  { key: 'imageUrl', label: '图片', image: true },
  { key: 'name', minWidth: 184, label: '商品名称' },
  { key: 'price', label: '抢购价', format: (price) => '¥' + money(price) },
  { key: 'remainingQuantity', label: '剩余 / 总量', format: (v, p) => v + ' / ' + p.totalQuantity },
  { key: 'saleStartAt', minWidth: 172, label: '开抢时间', format: dateTime },
  { key: 'saleStatus', label: '抢购状态', tag: true, format: (_, p) => productStatus(p) },
  { key: 'online', minWidth: 78, label: '上下架', format: (v) => (v ? '已上架' : '已下架') }
]
const filteredProducts = computed(() => {
  const { name, status, shelf } = productQuery.value
  const keyword = name.trim().toLowerCase()
  return products.value.filter(
    (item) =>
      item.name?.toLowerCase().includes(keyword) &&
      (!status || item.saleStatus === status) &&
      (!shelf || Boolean(item.online) === (shelf === 'online'))
  )
})

let requestId = 0

async function getList(query) {
  const id = ++requestId
  loading.value = true
  error.value = ''
  try {
    const result = await listProducts()
    if (id !== requestId) return
    products.value = result
    if (query) {
      productQuery.value = query
      queryKey.value++
    }
  } catch (e) {
    if (id === requestId) error.value = e.message
  } finally {
    if (id === requestId) loading.value = false
  }
}

function handleQuery() {
  getList({ ...queryParams })
}

function resetQuery() {
  Object.assign(queryParams, defaultProduct)
  // 仅清除尚未查询的草稿时，沿用已有数据并回到第一页。
  if (error.value || Object.keys(defaultProduct).some(key => productQuery.value[key] !== defaultProduct[key])) handleQuery()
  else queryKey.value++
}

function defaultForm() {
  return {
    id: null,
    name: '',
    imageUrl: '',
    description: '',
    price: '',
    quantity: 10,
    saleStartAt: businessMinute(),
    online: true
  }
}

function resetProduct() {
  productImageFile.value = null
  Object.assign(productForm, defaultForm())
}

function productStatus(product) {
  return productStatusOptions.find((option) => option.value === product.saleStatus)?.label || product.saleStatus
}

function handleAdd() {
  resetProduct()
  productModalOpen.value = true
  error.value = ''
}

function canEdit(p) {
  return p?.saleStatus === 1 && new Date(p.saleStartAt).getTime() > Date.now()
}

function handleUpdate(p) {
  if (!canEdit(p)) return getList()
  productImageFile.value = null
  Object.assign(productForm, {
    id: p.id,
    name: p.name || '',
    imageUrl: p.imageUrl || '',
    description: p.description || '',
    price: p.price ?? '',
    quantity: p.totalQuantity,
    saleStartAt: businessMinute(p.saleStartAt),
    online: Boolean(p.online)
  })
  productModalOpen.value = true
  error.value = ''
}

function closeProductModal() {
  productModalOpen.value = false
  resetProduct()
  error.value = ''
}

function selectProductImage(file) {
  productImageFile.value = file
  error.value = ''
}

async function submitForm() {
  saving.value = true
  error.value = ''
  try {
    if (productForm.id && !canEdit(products.value.find((p) => p.id === productForm.id))) {
      throw new Error('仅待开抢商品可以编辑')
    }
    if (
      !productForm.name.trim() ||
      Number(productForm.price) <= 0 ||
      Number(productForm.quantity) < 1 ||
      !productForm.saleStartAt
    ) {
      throw new Error('请填写完整商品信息')
    }
    if (!productImageFile.value && !productForm.imageUrl) throw new Error('请先选择商品图片')
    if (productImageFile.value) {
      const result = await uploadProductImage(productImageFile.value)
      productForm.imageUrl = result.url
      productImageFile.value = null
    }
    const body = {
      name: productForm.name.trim(),
      imageUrl: productForm.imageUrl,
      description: productForm.description,
      price: Number(productForm.price),
      quantity: Number(productForm.quantity),
      saleStartAt: productForm.saleStartAt,
      online: Number(productForm.online)
    }
    if (productForm.id) await updateProduct(productForm.id, body)
    else await addProduct(body)
    productModalOpen.value = false
    notify('商品计划已保存。')
    await getList()
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}

function showProduct(p) {
  productDetail.value = p
  productDetailOpen.value = true
}

function closeProductDetail() {
  productDetailOpen.value = false
  productDetail.value = null
}

async function handleOnline(product, online) {
  if (!(await confirmAction('确定' + (online ? '上架' : '下架') + '「' + product.name + '」吗？'))) return
  try {
    await setProductOnline(product.id, online)
    await getList()
    notify(online ? '商品已上架。' : '商品已下架。')
  } catch (e) {
    error.value = e.message
  }
}

function handleDelete(product) {
  if (product.saleStatus === 1 && !canEdit(product)) return getList()
  action.value = {
    title: '删除商品',
    danger: true,
    description: '确定删除「' + product.name + '」吗？',
    execute: delProduct,
    id: product.id,
    success: '商品已删除。'
  }
}

function actionSaved(row) {
  action.value = null
  notify(row.success)
  getList()
}

onMounted(getList)
</script>

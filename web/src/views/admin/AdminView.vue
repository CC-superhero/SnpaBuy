<template>
  <main class="admin-layout">
    <SideNavigation panel-class="admin-sidebar">
      <RouterLink class="brand" to="/admin"><span class="brand-mark">S</span>SnapBuy <span class="admin-badge">OPS</span></RouterLink>
      <div class="admin-label">WORKSPACE</div>
      <nav class="admin-nav">
        <button v-for="tab in tabs" :key="tab.key" :class="{ active: activeTab === tab.key }" @click="switchTab(tab.key)"><span class="admin-nav-icon">{{ tab.icon }}</span>{{ tab.label }}</button>
      </nav>
      <div class="admin-sidebar-bottom"><RouterLink class="nav-link" to="/user">← 返回用户端</RouterLink></div>
    </SideNavigation>

    <section class="admin-main">
      <header class="admin-topbar"><div><h1>{{ activeLabel }}</h1><p>SnapBuy 运营管理工作台 · 数据实时读取</p></div><div class="admin-topbar-user"><span class="avatar"><ProfileImage :src="auth.user?.avatarUrl" :fallback="auth.user?.nickname?.slice(0, 1) || '管'" alt="头像" /></span>{{ auth.user?.nickname }}<ProButton tone="secondary" @click="logout">退出</ProButton></div></header>
      <Feedback :message="error" :error="Boolean(error)" />

      <ProModal :open="productModalOpen" :title="productForm.id ? '编辑商品' : '发布商品'" :loading="saving" :busy="saving" @close="closeProductModal">
        <Feedback :message="error" :error="Boolean(error)" />
        <ProForm class="admin-form-grid admin-modal-form" @submit="saveProduct">
          <ProInput v-model="productForm.name" label="商品名称" placeholder="例如：轻盈降噪耳机" required />
          <ProImageUpload label="商品图片" :image-url="productForm.imageUrl" :file="productImageFile" @select="selectProductImage" @error="error = $event" />
          <ProInput v-model="productForm.price" label="抢购价（元）" type="number" min="0.01" step="0.01" required />
          <ProInput v-model="productForm.quantity" label="发布数量" type="number" min="1" step="1" required />
          <ProInput v-model="productForm.saleStartAt" label="开抢时间" type="datetime-local" required />
          <ProTextarea v-model="productForm.description" label="商品描述" placeholder="简单描述商品特点" />
          <ElCheckbox v-model="productForm.online" class="admin-online-toggle">发布后立即上架</ElCheckbox>
          <div class="admin-modal-actions">
            <ProButton type="submit" :loading="saving">{{ productForm.id ? '保存修改' : '确认发布' }}</ProButton>
            <ProButton tone="secondary" @click="closeProductModal">取消</ProButton>
          </div>
        </ProForm>
      </ProModal>

      <ProModal :open="productDetailOpen" title="商品详细信息" compact @close="closeProductDetail">
        <div v-if="productDetail" class="admin-product-detail">
          <ProfileImage :src="productDetail.imageUrl" :alt="productDetail.name" />
          <div class="admin-product-detail-grid">
            <span>商品 ID：{{ productDetail.id }}</span><span>商品名称：{{ productDetail.name }}</span><span>价格：¥{{ money(productDetail.price) }}</span>
            <span>总数量：{{ productDetail.totalQuantity }}</span><span>剩余库存：{{ productDetail.remainingQuantity }}</span><span>状态：{{ productStatus(productDetail) }}</span>
            <span>上下架：{{ productDetail.online ? '已上架' : '已下架' }}</span><span>开抢时间：{{ date(productDetail.saleStartAt) }}</span><span>描述：{{ productDetail.description || '—' }}</span>
          </div>
          <div class="admin-modal-actions"><ProButton tone="secondary" @click="closeProductDetail">返回商品列表</ProButton></div>
        </div>
      </ProModal>

      <ProModal :open="userDetailOpen" :title="userDetailTitle" :loading="userDetailLoading" @close="closeUserDetail">
        <Feedback :message="error" :error="Boolean(error)" />
        <div v-if="selected" class="admin-user-detail admin-modal-detail">
          <div class="admin-user-detail-grid">
            <span>用户 ID：{{ selected.id }}</span><span>昵称：{{ selected.nickname }}</span><span>手机号：{{ selected.phone }}</span>
            <span>邀请码：{{ selected.inviteCode }}</span><span>邀请人 ID：{{ selected.inviterId || '—' }}</span><span>积分：{{ Number(selected.points || 0).toLocaleString() }}</span>
            <span>姓名：{{ selected.fullName || '—' }}</span><span>地址：{{ selected.address || '—' }}</span><span>银行卡：{{ selected.bankCard || '—' }}</span>
            <span v-for="(label, field) in profileImages" :key="field" class="admin-user-image-detail">
              {{ label }}：<ProfileImage :src="selected[field]" :alt="label" fallback="—" />
            </span>
            <span>身份证号：{{ selected.idCard || '—' }}</span>
          </div>
          <div class="admin-detail-heading"><strong>此用户的库存</strong><span>{{ selectedInventory.length }} 条</span></div>
          <DataList label="用户库存" :columns="inventoryColumns" :items="selectedInventory" empty="该用户当前没有库存。">
            <template #actions="{ item }">
              <ProButton tone="secondary" @click="inventoryAction(item, 'transfer')">转移</ProButton>
              <ProButton tone="secondary" @click="inventoryAction(item, 'adjust')">调整数量</ProButton>
              <ProButton tone="outline" @click="forceInventory(item, item.status !== 'LISTED')">{{ item.status === 'LISTED' ? '强制下架' : '强制上架' }}</ProButton>
              <ProButton tone="danger" @click="inventoryAction(item, 'remove')">移除</ProButton>
            </template>
          </DataList>
          <div class="admin-modal-actions"><ProButton @click="openEditUser(selected)">编辑资料</ProButton><ProButton tone="secondary" @click="closeUserDetail">{{ inviters.length ? '返回下级成员' : '返回用户列表' }}</ProButton></div>
        </div>
      </ProModal>

      <ProModal :open="userEditOpen" :title="userEditTitle" :loading="userEditLoading" :busy="saving" @close="closeUserEdit">
        <Feedback :message="error" :error="Boolean(error)" />
        <ProForm v-if="!userEditLoading" class="admin-user-edit" @submit="saveUser">
          <ProInput v-model="userEditForm.phone" label="登录手机号" />
          <ProInput v-model="userEditForm.newPassword" label="重置密码（选填）" placeholder="留空则不修改" />
          <ProInput v-model="userEditForm.nickname" label="昵称" />
          <ProInput v-model="userEditForm.fullName" label="姓名" />
          <ProInput v-model="userEditForm.address" label="地址" />
          <ProInput v-model="userEditForm.bankCard" label="银行卡" />
          <ProInput v-model="userEditForm.idCard" label="身份证号" />
          <ProImageUpload v-for="(label, field) in profileImages" :key="field" compact :label="label"
            :image-url="userEditForm[field]" @select="userEditForm[field] = $event" @error="error = $event" />
          <div class="admin-modal-actions"><ProButton type="submit" :loading="saving">保存资料</ProButton><ProButton tone="secondary" @click="closeUserEdit">取消</ProButton></div>
        </ProForm>
      </ProModal>

      <template v-if="activeTab === 'overview'">
        <ProLoading v-if="loading" />
        <template v-else-if="dashboard">
          <div class="admin-metrics">
            <SpotlightCard class="admin-metric">
              <span class="admin-metric-icon admin-metric-icon--users" aria-hidden="true"><svg viewBox="0 0 24 24"><circle cx="9" cy="8" r="3.5"/><path d="M2.8 20v-1.5a6.2 6.2 0 0 1 12.4 0V20zM16 5a3.5 3.5 0 0 1 0 6.8M18 14a4.7 4.7 0 0 1 3.2 4.5V20h-3"/></svg></span>
              <span>注册用户</span><strong>{{ dashboard.users }}</strong><small>封禁 {{ dashboard.bannedUsers }} 人</small>
            </SpotlightCard>
            <SpotlightCard class="admin-metric">
              <span class="admin-metric-icon admin-metric-icon--sale" aria-hidden="true"><svg viewBox="0 0 24 24"><path d="m13.2 2.5-9 11h7l-.4 8 9-11h-7z"/></svg></span>
              <span>正在开抢</span><strong>{{ dashboard.onSaleProducts }}</strong><small>商品共 {{ dashboard.products }} 款</small>
            </SpotlightCard>
            <SpotlightCard class="admin-metric">
              <span class="admin-metric-icon admin-metric-icon--inventory" aria-hidden="true"><svg viewBox="0 0 24 24"><path d="m12 2.8 8.5 4.6v9.2L12 21.2l-8.5-4.6V7.4zM3.8 7.7 12 12l8.2-4.3M12 12v9"/></svg></span>
              <span>库存记录</span><strong>{{ dashboard.inventoryItems }}</strong><small>用户仓库</small>
            </SpotlightCard>
            <SpotlightCard class="admin-metric">
              <span class="admin-metric-icon admin-metric-icon--points" aria-hidden="true"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M15.7 8.6c-.7-.7-1.8-1.1-3.1-1.1-1.8 0-3 1-3 2.3 0 3.4 6.7 1.1 6.7 4.5 0 1.3-1.2 2.3-3.2 2.3-1.4 0-2.7-.5-3.6-1.4M12.5 5.8v1.7m0 9.2v1.6"/></svg></span>
              <span>积分总余额</span><strong>{{ Number(dashboard.pointsIssued).toLocaleString() }}</strong><small>所有账户合计</small>
            </SpotlightCard>
            <SpotlightCard class="admin-metric">
              <span class="admin-metric-icon admin-metric-icon--spending" aria-hidden="true"><svg viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="M3 9h18m-13 5h4m-4 2h2"/></svg></span>
              <span>系统消费总额</span><strong>¥{{ money(dashboard.consumptionTotal) }}</strong><small>累计模拟实付</small>
            </SpotlightCard>
          </div>
          <div class="heat-panels">
            <ActivityHeatmap :times="logs.map(log => log.createdAt)" />
            <ActivityHeatmap schedule :times="products.filter(p => p.online).map(p => p.saleStartAt)" />
          </div>
        </template>
        <div class="overview-buttons"><ProButton tone="secondary" :loading="loading" @click="refresh()">刷新数据</ProButton></div>
      </template>

      <section v-else-if="activeTab === 'products'" class="admin-panel">
        <div class="admin-panel-head">
          <h2>商品列表</h2>
          <ProButton @click="openCreateProduct">发布商品</ProButton>
        </div>
        <div class="admin-panel-toolbar">
          <ProInput v-model="productDraft.name" label="商品名称" placeholder="输入商品名称" />
          <ProSelect v-model="productDraft.status" label="商品状态" :options="productStatusOptions" />
          <ProSelect v-model="productDraft.shelf" label="上下架" :options="productShelfOptions" />
          <div class="admin-toolbar-actions">
            <ProButton :loading="loading" @click="refresh(productDraft)">查询</ProButton>
            <ProButton tone="secondary" @click="Object.assign(productDraft, defaultProduct)">重置</ProButton>
          </div>
        </div>
        <DataList class="product-table" label="商品列表" :columns="productColumns" :items="filteredProducts" :loading="loading" :query-key="queryKey" empty="没有符合条件的商品">
          <template #name="{ item }"><ProButton tone="plain" class="table-detail-link" @click="showProduct(item)">{{ item.name }}</ProButton></template>
          <template #imageUrl="{ item }">
            <ProButton tone="plain" class="table-detail-link" @click="showProduct(item)"><ProfileImage class="data-list-image" :src="item.imageUrl" :alt="item.name" /></ProButton>
          </template>
          <template #actions="{ item }">
            <ProButton tone="secondary" @click="showProduct(item)">详情</ProButton>
            <ProButton tone="secondary" :disabled="item.saleStatus !== 'SCHEDULED'" @click="editProduct(item)">编辑</ProButton>
            <ProButton tone="outline" @click="setProductOnline(item, !item.online)">{{ item.online ? '下架' : '重新上架' }}</ProButton>
            <ProButton tone="danger" @click="deleteProduct(item)">删除</ProButton>
          </template>
        </DataList>
      </section>

      <section v-else-if="activeTab === 'orders'" class="admin-panel">
        <div class="admin-panel-head">
          <div><h2>全部订单</h2><p>按下单时间倒序显示所有用户的抢购与闲置交易订单</p></div>
          <ProButton tone="secondary" :loading="loading" @click="refresh()">刷新</ProButton>
        </div>
        <div class="admin-panel-toolbar">
          <ProInput v-model="orderDraft.orderId" label="订单编号" placeholder="输入订单编号" />
          <ProSelect v-model="orderDraft.orderType" label="订单类型" :options="orderTypeOptions" />
          <ProInput v-model="orderDraft.productName" label="商品名称" placeholder="输入商品名称" />
          <ProInput v-model="orderDraft.sellerNickname" label="卖家昵称" placeholder="输入卖家昵称" />
          <div class="admin-toolbar-actions">
            <ProButton :loading="loading" @click="refresh(orderDraft)">查询</ProButton>
            <ProButton tone="secondary" :disabled="loading" @click="resetOrderFilter">重置</ProButton>
          </div>
        </div>
        <ProLoading v-if="loading && !orders.length" />
        <Feedback v-else-if="error" :message="error" error />
        <DataList v-else label="全部订单" :columns="orderColumns" :items="orders" :loading="loading" empty="暂无订单记录">
          <template #orderType="{ item }"><span class="table-tag">{{ orderTypeName(item.orderType) }}</span></template>
          <template #amount="{ item }"><span>¥{{ money(item.amount) }}</span></template>
          <template #pointsDiscount="{ item }"><span>¥{{ money(item.pointsDiscount) }}</span></template>
          <template #couponDiscount="{ item }"><span>¥{{ money(item.couponDiscount) }}</span></template>
          <template #simulatedPaid="{ item }"><strong>¥{{ money(item.simulatedPaid) }}</strong></template>
          <template #actions="{ item }"><ProButton tone="secondary" @click="orderDetail = item">详情</ProButton></template>
        </DataList>
      </section>
      <section v-else-if="activeTab === 'users'" class="admin-panel">
        <div class="admin-panel-head"><h2>用户列表</h2></div>
        <UserList ref="userList" v-on="userActions" />
        <ProModal v-for="(inviter, index) in inviters" :key="inviter.id" open
          :title="'下级成员 · ' + inviter.nickname" @close="inviters.pop()">
          <div class="admin-invited">
            <Feedback :message="error" :error="Boolean(error)" />
            <UserList ref="memberLists" :inviter-id="inviter.id" v-on="userActions" />
            <div class="admin-modal-actions"><ProButton tone="secondary" @click="inviters.pop()">{{ index ? '返回上一级' : '返回用户列表' }}</ProButton></div>
          </div>
        </ProModal>
      </section>
      <section v-else-if="activeTab === 'settings'" class="admin-panel">
        <div class="admin-panel-head"><div><h2>业务比例与优惠券</h2><p>变更后对后续抢购、邀请奖励和发券生效。</p></div></div>
        <ProForm class="admin-form-grid config-grid" @submit="saveSettings">
          <ProInput v-model="settings.purchasePointsPerYuan" label="抢购积分（每消费 1 元）" type="number" min="0.01" step="0.01" />
          <ProInput v-model="settings.invitePointsPerYuan" label="邀请积分（每消费 1 元）" type="number" min="0" step="0.01" />
          <ProInput v-model="settings.couponAmount" label="优惠券默认面额（元）" type="number" min="0.01" step="0.01" />
          <div class="config-note">优惠券长期有效，每单最多一张，可以叠加积分。{{ couponRule }}。</div>
          <ProButton type="submit" :loading="saving">保存设置</ProButton>
        </ProForm>
      </section>
      <section v-else-if="activeTab === 'logs' || activeTab === 'overview'" class="admin-panel">
        <div class="admin-panel-head">
          <div><h2>{{ activeTab === 'logs' ? '管理操作记录' : '最近操作' }}</h2><p>显示最近 {{ activeTab === 'logs' ? 100 : 5 }} 条管理操作</p></div>
          <ProButton v-if="activeTab === 'overview'" tone="secondary" @click="switchTab('logs')">查看全部</ProButton>
          <ProButton v-else tone="secondary" :loading="loading" @click="refresh()">刷新</ProButton>
        </div>
        <DataList label="操作记录" :columns="logColumns" :items="activeTab === 'logs' ? logs : logs.slice(0, 5)"
          :loading="loading" :paginate="activeTab === 'logs'" empty="暂无操作记录">
          <template #detail="{ item }"><span class="log-summary">{{ item.detail }}</span></template>
          <template #actions="{ item }"><ProButton tone="secondary" @click="logDetail = item">详情</ProButton></template>
        </DataList>
      </section>
      <ProModal :open="Boolean(logDetail)" title="操作详情" compact @close="logDetail = null">
        <div v-if="logDetail" class="log-detail">
          <strong>{{ logDetail.action }}</strong>
          <p>{{ logDetail.operatorName }} · {{ date(logDetail.createdAt) }}</p>
          <p>被操作ID：{{ logDetail.targetId ?? '—' }}</p>
          <p>{{ logDetail.detail }}</p>
        </div>
      </ProModal>
      <ProModal :open="Boolean(orderDetail)" title="订单详情" compact @close="orderDetail = null">
        <div v-if="orderDetail" class="log-detail">
          <ProfileImage class="admin-order-detail-image" :src="orderDetail.imageUrl" :alt="orderDetail.productName" />
          <strong>订单 #{{ orderDetail.id }} · {{ orderTypeName(orderDetail.orderType) }}</strong>
          <p>商品：{{ orderDetail.productName }}　数量：{{ orderDetail.quantity }}</p>
          <p>买家：{{ orderDetail.buyerNickname }}（手机号：{{ orderDetail.buyerPhone }}）</p>
          <p>卖家：{{ orderDetail.sellerNickname }}（手机号：{{ orderDetail.sellerPhone }}）</p>
          <p>商品金额：¥{{ money(orderDetail.amount) }}　积分抵扣：¥{{ money(orderDetail.pointsDiscount) }}</p>
          <p>优惠券抵扣：¥{{ money(orderDetail.couponDiscount) }}　模拟实付：¥{{ money(orderDetail.simulatedPaid) }}</p>
          <p>下单时间：{{ date(orderDetail.createdAt) }}</p>
        </div>
      </ProModal>
      <AdminAction :action="action" @close="action = null" @saved="actionSaved" />
    </section>
  </main>
</template>
<script setup>
import { ElCheckbox } from 'element-plus'
import 'element-plus/es/components/checkbox/style/css'
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { api, sendFile, sendProfile, profileImages } from '../../services/api'
import { notify } from '../../services/notify'
import { couponRule } from '../../services/couponRule'
import { auth, clearSession, updateUser } from '../../stores/auth'
import ProInput from '../../components/ProInput.vue'
import ProForm from '../../components/ProForm.vue'
import ProTextarea from '../../components/ProTextarea.vue'
import ProButton from '../../components/ProButton.vue'
import SideNavigation from '../../components/SideNavigation.vue'
import ProfileImage from '../../components/ProfileImage.vue'
import ProImageUpload from '../../components/ProImageUpload.vue'
import ProModal from '../../components/ProModal.vue'
import ProSelect from '../../components/ProSelect.vue'
import Feedback from '../../components/Feedback.vue'
import DataList from '../../components/DataList.vue'
import ProLoading from '../../components/ProLoading.vue'
import ActivityHeatmap from './ActivityHeatmap.vue'
import UserList from './UserList.vue'
import SpotlightCard from '../../components/SpotlightCard.vue'
import AdminAction from './AdminAction.vue'

const tabs = [{ key: 'overview', label: '运营概览', icon: '◫' }, { key: 'products', label: '商品列表', icon: '✦' }, { key: 'users', label: '用户与库存', icon: '◎' }, { key: 'orders', label: '订单管理', icon: '▤' }, { key: 'settings', label: '业务设置', icon: '⚙' }, { key: 'logs', label: '操作记录', icon: '◷' }]
const router = useRouter()
const activeTab = ref(['overview', 'products', 'users', 'orders', 'settings', 'logs'].includes(new URLSearchParams(location.search).get('tab')) ? new URLSearchParams(location.search).get('tab') : 'overview')
const activeLabel = computed(() => tabs.find(tab => tab.key === activeTab.value)?.label || '运营概览')
const dashboard = ref(null), products = ref([]), userList = ref(null), logs = ref([]), orders = ref([])
const settings = reactive({ purchasePointsPerYuan: 10, invitePointsPerYuan: .01, couponAmount: 50 })
const productForm = reactive({ id: null, name: '', imageUrl: '', description: '', price: '', quantity: 10, saleStartAt: dateInput(new Date()), online: true })
const productImageFile = ref(null), productModalOpen = ref(false), productDetailOpen = ref(false), productDetail = ref(null)
const loading = ref(false), saving = ref(false), error = ref('')
const userDetailOpen = ref(false), userDetailLoading = ref(false), selected = ref(null), selectedInventory = ref([])
const inviters = ref([]), memberLists = ref([])
const userActions = {
  detail: selectUser, edit: openEditUser, ban: toggleBan, grant, remove: deleteUser,
  members: item => inviters.value.push(item),
}
const userEditOpen = ref(false), userEditLoading = ref(false), userEditId = ref(null)
const userEditForm = reactive({ phone: '', newPassword: '', nickname: '', fullName: '', address: '', bankCard: '', wechatCode: '', alipayCode: '', avatarUrl: '', idCard: '' })
const userDetailTitle = computed(() => selected.value ? selected.value.nickname + ' · 详情 / 库存' : '用户详情 / 库存')
const userEditTitle = computed(() => userEditId.value ? '编辑用户资料 · ID ' + userEditId.value : '编辑用户资料')
const defaultProduct = { name: '', status: '', shelf: 'all' }
const productDraft = reactive({ ...defaultProduct })
const productQuery = ref({ ...defaultProduct })
const defaultOrderFilter = { orderId: '', orderType: '', productName: '', sellerNickname: '' }
const orderDraft = reactive({ ...defaultOrderFilter })
const orderQuery = ref({ ...defaultOrderFilter })
const queryKey = ref(0), action = ref(null), logDetail = ref(null), orderDetail = ref(null)
const orderTypeOptions = [{ label: '全部类型', value: '' }, { label: '限时抢购', value: 'FLASH_SALE' }, { label: '闲置交易', value: 'MARKETPLACE' }, { label: '历史库存', value: 'LEGACY' }]
const productStatusOptions = [{ label: '全部状态', value: '' }, { label: '正在开抢', value: 'ON_SALE' }, { label: '待开抢', value: 'SCHEDULED' }, { label: '已售罄', value: 'SOLD_OUT' }, { label: '已下架', value: 'OFFLINE' }]
const productShelfOptions = [{ label: '全部上下架', value: 'all' }, { label: '已上架', value: 'online' }, { label: '已下架', value: 'offline' }]
const inventoryColumns = [
  { key: 'imageUrl', label: '图片', image: true },
  { key: 'ownerId', label: '持有人 ID' },
  { key: 'productName', label: '商品名称' },
  { key: 'id', label: '库存 ID' },
  { key: 'quantity', label: '库存' },
  { key: 'listingPrice', label: '售价', format: (v, item) => '¥' + money(v ?? item.purchasePrice) },
  { key: 'status', label: '状态', tag: true, format: v => v === 'LISTED' ? '闲置在售' : '在库' },
]
const productColumns = [{ key: 'imageUrl', label: '图片', image: true }, { key: 'name', minWidth: 184, label: '商品名称' }, { key: 'price', label: '抢购价', format: price => '¥' + money(price) }, { key: 'remainingQuantity', label: '剩余 / 总量', format: (v,p) => v + ' / ' + p.totalQuantity }, { key: 'saleStartAt', minWidth: 172, label: '开抢时间', format: date }, { key: 'saleStatus', label: '抢购状态', tag: true, format: (_,p) => productStatus(p) }, { key: 'online', minWidth: 78, label: '上下架', format: v => v ? '已上架' : '已下架' }]
const logColumns = [{ key: 'createdAt', label: '操作时间', format: date }, { key: 'operatorName', label: '操作人' }, { key: 'targetId', label: '被操作ID', format: id => id ?? '—' }, { key: 'action', label: '操作类型', tag: true }, { key: 'detail', label: '操作内容' }]
const orderColumns = [
  { key: 'orderType', label: '订单类型', minWidth: 110 }, { key: 'id', label: '订单编号', minWidth: 170 },
  { key: 'buyerNickname', label: '买家昵称', minWidth: 120 }, { key: 'sellerNickname', label: '卖家昵称', minWidth: 120 },
  { key: 'productName', label: '商品名称', minWidth: 170 }, { key: 'quantity', label: '数量' },
  { key: 'amount', label: '商品金额' }, { key: 'pointsDiscount', label: '积分抵扣' },
  { key: 'couponDiscount', label: '优惠券抵扣' }, { key: 'simulatedPaid', label: '模拟实付' },
  { key: 'createdAt', label: '下单时间', minWidth: 180 },
]
const filteredProducts = computed(() => products.value.filter(p => p.name?.toLowerCase().includes(productQuery.value.name.trim().toLowerCase()) && (!productQuery.value.status || p.saleStatus === productQuery.value.status) && (productQuery.value.shelf === 'all' || p.online === (productQuery.value.shelf === 'online'))))
let requestId = 0
watch(activeTab, () => refresh(), { immediate: true })
function switchTab(tab) { router.replace({ path: '/admin', query: { tab } }); activeTab.value = tab }
async function refresh(draft) {
  const id = ++requestId, tab = activeTab.value, query = draft ? { ...draft } : null
  loading.value = true; error.value = ''
  try {
    if (tab === 'overview') { const [a,b,c] = await Promise.all([api('/admin/dashboard'), api('/admin/products'), api('/admin/operations')]); if (id !== requestId) return; dashboard.value = a; products.value = b; logs.value = c }
    else if (tab === 'products') { const data = await api('/admin/products'); if (id !== requestId) return; products.value = data; if (query) productQuery.value = query }
    else if (tab === 'users') await Promise.all([userList.value?.load(), ...memberLists.value.map(list => list.load())])
    else if (tab === 'logs') { const data = await api('/admin/operations'); if (id === requestId) logs.value = data }
    else if (tab === 'orders') { const data = await api('/admin/orders', query || orderQuery.value); if (id !== requestId) return; orders.value = data; if (query) orderQuery.value = query }
    else { const data = await api('/admin/settings'); if (id === requestId) Object.assign(settings, data) }
    if (query) queryKey.value++
  } catch (e) { if (id === requestId) error.value = e.message }
  finally { if (id === requestId) loading.value = false }
}
function resetOrderFilter() { Object.assign(orderDraft, defaultOrderFilter); error.value = '' }
function dateInput(value) { const d = new Date(value.getTime() - value.getTimezoneOffset() * 60000); return d.toISOString().slice(0,16) }
function date(value) { return value ? new Date(value).toLocaleString('zh-CN') : '—' }
function money(value) { return Number(value || 0).toFixed(2) }
function productStatus(p) { return ({ ON_SALE: '正在开抢', SCHEDULED: '待开抢', SOLD_OUT: '已售罄', OFFLINE: '已下架' })[p.saleStatus] || p.saleStatus }
function orderTypeName(type) { return ({ FLASH_SALE: '限时抢购', MARKETPLACE: '闲置交易', LEGACY: '历史库存' })[type] || '订单' }
function logout() { clearSession(); router.replace('/login') }

function resetProduct() { productImageFile.value = null; Object.assign(productForm, { id:null, name:'', imageUrl:'', description:'', price:'', quantity:10, saleStartAt:dateInput(new Date()), online:true }) }
function openCreateProduct() { resetProduct(); productModalOpen.value=true; error.value='' }
function canEdit(p) {
  return p?.saleStatus === 'SCHEDULED' && new Date(p.saleStartAt).getTime() > Date.now()
}
function editProduct(p) {
  if (!canEdit(p)) return refresh()
  productImageFile.value=null; Object.assign(productForm,{id:p.id,name:p.name||'',imageUrl:p.imageUrl||'',description:p.description||'',price:p.price??'',quantity:p.totalQuantity,saleStartAt:String(p.saleStartAt||'').slice(0,16),online:Boolean(p.online)}); productModalOpen.value=true; error.value='' }
function closeProductModal() { productModalOpen.value=false; resetProduct(); error.value='' }
function selectProductImage(file) { productImageFile.value=file; error.value='' }
async function saveProduct() {
  saving.value=true; error.value=''
  try {
    if (productForm.id && !canEdit(products.value.find(p => p.id === productForm.id))) throw new Error('仅待开抢商品可以编辑')
    if (!productForm.name.trim() || Number(productForm.price)<=0 || Number(productForm.quantity)<1 || !productForm.saleStartAt) throw new Error('请填写完整商品信息')
    if (!productImageFile.value && !productForm.imageUrl) throw new Error('请先选择商品图片')
    if (productImageFile.value) { const result=await api('/admin/products/image',sendFile(productImageFile.value)); productForm.imageUrl=result.url; productImageFile.value=null }
    const body={name:productForm.name.trim(),imageUrl:productForm.imageUrl,description:productForm.description,price:Number(productForm.price),quantity:Number(productForm.quantity),saleStartAt:productForm.saleStartAt,online:productForm.online}
    if(productForm.id) await api('/admin/products/update', { id: productForm.id, data: body }); else await api('/admin/products/create', body)
    productModalOpen.value=false; notify('商品计划已保存。'); await refresh()
  } catch(e) { error.value=e.message } finally { saving.value=false }
}
function showProduct(p) { productDetail.value=p; productDetailOpen.value=true }
function closeProductDetail() { productDetailOpen.value=false; productDetail.value=null }
async function setProductOnline(p,value) { try { await api('/admin/products/online', { id: p.id, data: value }); await refresh(); notify(value?'商品已上架。':'商品已下架。') } catch(e) { error.value=e.message } }
function deleteProduct(p) { action.value={title:'删除商品',danger:true,description:'确定删除「'+p.name+'」吗？',path:'/admin/products/delete',id:p.id,success:'商品已删除。'} }
async function selectUser(person) {
  selected.value={...person}; selectedInventory.value=[]; userDetailOpen.value=true; userDetailLoading.value=true; error.value=''
  try { const [detail,items]=await Promise.all([api('/admin/users/detail', { id: person.id }),api('/admin/users/inventory', { id: person.id })]); if(selected.value?.id!==person.id)return; selected.value=detail; selectedInventory.value=items }
  catch(e) { if(selected.value?.id===person.id)error.value=e.message } finally { if(selected.value?.id===person.id)userDetailLoading.value=false }
}
function closeUserDetail() { userDetailOpen.value=false; userDetailLoading.value=false; selected.value=null; selectedInventory.value=[] }
async function openEditUser(person) {
  closeUserDetail(); userEditId.value=person.id; userEditOpen.value=true; userEditLoading.value=true; error.value=''
  try {
    const d = await api('/admin/users/detail', { id: person.id })
    if (userEditId.value !== person.id) return
    for (const key of Object.keys(userEditForm)) userEditForm[key] = key === 'newPassword' ? '' : d[key] || ''
  } catch (e) {
    if (userEditId.value === person.id) { closeUserEdit(); error.value = e.message }
  } finally { if (userEditId.value === person.id) userEditLoading.value = false }
}
function closeUserEdit() {
  userEditOpen.value=false; userEditId.value=null; userEditLoading.value=false
  for (const key of Object.keys(userEditForm)) userEditForm[key] = ''
}
function deleteUser(person) { action.value={title:'注销账号',danger:true,description:'确定注销「'+person.nickname+'」（ID '+person.id+'）吗？注销会清除个人资料并停用登录账号。',path:'/admin/users/delete',id:person.id,success:'账号已注销，个人资料已清除。'} }
async function grant(person, kind) {
  const points = kind === 'points'
  try {
    const amount = points ? 100 : (await api('/admin/settings')).couponAmount
    action.value = { kind, title: points ? '发放积分' : '发放优惠券', amount,
      description: '接收人　' + person.nickname + '（ID ' + person.id + '）',
      path: points ? '/admin/users/points' : '/admin/users/coupons', id: person.id,
      success: points ? '积分已发放。' : '优惠券已发放。' }
  } catch (e) { error.value = e.message }
}
function inventoryAction(item,kind) { const map={transfer:['转移库存','/transfer','库存已转移，双方已收到站内信。'],adjust:['调整数量','/quantity','库存数量已更新。'],remove:['移除库存','/delete','库存已移除。']}; const [title,suffix,success]=map[kind]; action.value={kind,title,success,danger:kind==='remove',quantity:item.quantity,ownerId:item.ownerId,description:(kind==='remove'?'确定移除这条库存吗？':'')+'「'+item.productName+'」当前库存 '+item.quantity+' 件',path:'/admin/inventory'+suffix,id:item.id} }
async function actionSaved(row) { action.value=null; notify(row.success); if(userDetailOpen.value){ try{await refreshSelected()}catch(e){error.value=e.message} } else await refresh() }
async function saveUser() {
  if (!userEditId.value) return
  saving.value = true
  try {
    const result = await api('/admin/users/update', sendProfile(userEditForm, userEditId.value))
    if (selected.value?.id === result.id) selected.value = result
    if (result.id === auth.user?.id) updateUser(result)
    await refresh()
    closeUserEdit()
    notify('用户资料已保存。')
  } catch (e) { error.value = e.message }
  finally { saving.value = false }
}
async function toggleBan(person) { try { await api(person.banned ? '/admin/users/activate' : '/admin/users/ban', { id: person.id }); await refresh(); notify(person.banned?'账号已恢复。':'账号已封禁。') } catch(e){error.value=e.message} }
async function forceInventory(item,listed) { try { await api(listed ? '/admin/inventory/list' : '/admin/inventory/unlist', { id: item.id }); await refreshSelected(); notify(listed?'已强制上架。':'已强制下架。') } catch(e){error.value=e.message} }
async function refreshSelected() { if(selected.value){selectedInventory.value=await api('/admin/users/inventory', { id: selected.value.id }); await refresh()} }
async function saveSettings() { saving.value=true; try { Object.assign(settings,await api('/admin/settings/update',{purchasePointsPerYuan:Number(settings.purchasePointsPerYuan),invitePointsPerYuan:Number(settings.invitePointsPerYuan),couponAmount:Number(settings.couponAmount)})); notify('业务设置已保存。') } catch(e){error.value=e.message} finally{saving.value=false} }
</script>

<style scoped>
.admin-badge { margin-left: auto; padding: 4px 6px; border-radius: 6px; color: #755caa; background: #f0eafb; font-size: 8px; letter-spacing: .7px; }
.admin-modal-detail .admin-user-detail-grid {
  gap: 12px;
  color: #41536d;
  font-size: 14px;
  line-height: 1.7;
}
.admin-modal-detail .admin-user-detail-grid > span {
  min-width: 0;
  overflow-wrap: anywhere;
}
.admin-modal-detail .admin-detail-heading { margin-top: 22px; font-size: 15px; }
.admin-modal-detail .admin-detail-heading span { font-size: 13px; }
.admin-user-edit { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.admin-user-edit .button { align-self: end; }
.admin-detail-heading { display: flex; justify-content: space-between; margin: 14px 0 9px; color: #606474; font-size: 11px; }
.admin-detail-heading span { color: #9a9ca6; }
.admin-modal-form { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.admin-modal-form .image-upload-field, .admin-modal-form .admin-modal-actions { grid-column: 1 / -1; }
.admin-online-toggle { display: flex; align-items: center; gap: 9px; color: #596a82; font-size: 13px; }
.admin-online-toggle input { width: 16px; height: 16px; accent-color: #2563eb; }
.admin-modal-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 12px; margin-top: 16px; }
.admin-modal-detail { margin: 0; padding: 0; background: #fff; }
.admin-product-detail { display: grid; gap: 16px; }
.admin-product-detail > img { width: 100%; max-height: 300px; border-radius: 14px; background: #f5f7fb; object-fit: contain; }
.admin-product-detail-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; color: #596a82; font-size: 13px; line-height: 1.6; }
.admin-product-detail-grid span { min-width: 0; overflow-wrap: anywhere; }
.config-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.config-note { grid-column: 1/-1; padding: 14px; border-radius: 12px; color: #746c68; background: #faf5f1; font-size: 10px; line-height: 1.75; }
.admin-order-detail-image { width: min(100%, 360px); height: 230px; margin-bottom: 8px; border-radius: 12px; }
@media (max-width: 900px) { .admin-user-edit, .admin-product-detail-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 650px) { .admin-form-grid, .config-grid, .admin-user-edit, .admin-modal-form { grid-template-columns: 1fr; } .admin-product-detail-grid { grid-template-columns: 1fr; } .admin-modal-detail .admin-user-detail-grid { grid-template-columns: 1fr; } .admin-modal-detail .admin-modal-actions { justify-content: flex-start; } }
</style>

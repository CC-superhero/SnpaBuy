<template>
  <div class="user-home-page">
    <section ref="hero" class="hero user-home-hero" :aria-busy="initialLoad">
      <div class="hero-copy user-home-hero-copy">
        <RouterLink v-if="canBrowse" class="hero-kicker" :to="liveList">
          <span class="live-dot"></span>
          TODAY'S LIMITED DROP
        </RouterLink>
        <h1>
          好物限时上新，
          <br />
          <span>{{ pending || featured.length ? '先到先得。' : '敬请期待。' }}</span>
        </h1>
        <p>精选限量商品，每场开抢数量有限。抢到的好物会自动存入你的仓库。</p>
        <div class="hero-actions">
          <ProButton v-if="pending || (initialLoad && currentFeatured)" disabled>立即抢购　↗</ProButton>
          <ProButton
            v-else-if="currentFeatured"
            :to="{ path: '/user/checkout', state: { productId: currentFeatured.id } }"
          >
            立即抢购　↗
          </ProButton>
          <ProButton v-else-if="canBrowse" to="/user/products">查看商品列表　↗</ProButton>
          <ProButton v-if="currentFeatured && canBrowse" class="hero-browse" tone="plain" :to="liveList">浏览全部商品 →</ProButton>
        </div>
        <div class="user-home-countdown">
          <span class="live-dot"></span>
          {{ countdownText }}
        </div>
      </div>
      <div v-if="currentFeatured" class="user-home-featured" :inert="initialLoad" role="region" aria-label="主推抢购商品">
        <RouterLink
          class="user-home-featured-image"
          :to="{ path: '/user/checkout', state: { productId: currentFeatured.id } }"
        >
          <ProfileImage :src="currentFeatured.imageUrl" :alt="currentFeatured.name" fit="contain" />
        </RouterLink>
        <div class="user-home-featured-price">
          <span>正在开抢</span>
          <strong>¥{{ money(currentFeatured.price) }}</strong>
        </div>
        <div class="user-home-featured-stock">限量抢购 · 剩余 {{ currentFeatured.remainingQuantity }} 件</div>
        <div class="user-home-featured-caption">
          <div>
            <strong>{{ currentFeatured.name }}</strong>
            <span>本场精选 · 库存实时更新</span>
          </div>
          <RouterLink
            class="user-featured-buy"
            :to="{ path: '/user/checkout', state: { productId: currentFeatured.id } }"
          >
            立即抢购 →
          </RouterLink>
        </div>
      </div>
      <div v-else-if="pending" class="user-home-featured" aria-hidden="true"></div>
      <div v-else class="user-home-empty-art"><img src="/images/hero-earbuds.svg" alt="SnapBuy 限时好物" /></div>
    </section>

    <section class="live-products-section">
      <div class="section-heading live-products-heading">
        <div class="live-products-heading-copy">
          <span class="live-products-heading-icon" aria-hidden="true">✦</span>
          <div>
            <div class="live-products-eyebrow">
              <span class="live-dot"></span>
              LIVE DROP
            </div>
            <h2>正在开抢的商品</h2>
            <p>共 {{ pending ? '—' : featured.length }} 件 · 库存实时更新</p>
          </div>
        </div>
        <RouterLink v-if="canBrowse" class="live-products-link" :to="liveList">商品列表 →</RouterLink>
      </div>
      <div v-if="featured.length" class="product-grid">
        <SpotlightCard v-for="product in featured" :key="product.id" as="article" class="product-card">
          <div class="product-image">
            <ProfileImage :src="product.imageUrl" :alt="product.name" loading="lazy" decoding="async" />
            <span class="product-badge">正在开抢</span>
          </div>
          <div class="product-info">
            <h3 class="product-title">
              <ProButton tone="plain" class="product-trigger" @click="detail = product">{{ product.name }}</ProButton>
            </h3>
            <p class="product-desc">{{ product.description || '限时开抢，数量有限。' }}</p>
            <div class="product-price">
              <small>¥</small>
              {{ money(product.price) }}
            </div>
            <div class="stock-caption">
              <span>剩余 {{ product.remainingQuantity }} 件</span>
            </div>
            <div class="product-card-bottom">
              <span class="sale-status">正在开抢</span>
              <ProButton :disabled="initialLoad" :to="{ path: '/user/checkout', state: { productId: product.id } }"> 立即抢购 → </ProButton>
            </div>
          </div>
        </SpotlightCard>
      </div>
      <div v-else-if="!pending" class="empty-state">当前暂无正在开抢的商品。</div>
    </section>

    <ProModal :open="Boolean(detail)" title="商品详情" @close="detail = null">
      <section v-if="detail" class="catalog-detail">
        <ProfileImage fit="contain" :src="detail.imageUrl" :alt="detail.name" />
        <div class="catalog-detail-copy">
          <h2>{{ detail.name }}</h2>
          <p>{{ detail.description || '限时开抢，数量有限。' }}</p>
          <strong>¥{{ money(detail.price) }}</strong>
          <p>剩余 {{ detail.remainingQuantity }} 件</p>
          <ProButton
            v-if="detail.remainingQuantity > 0"
            :disabled="initialLoad"
            :to="{ path: '/user/checkout', state: { productId: detail.id } }"
          >
            立即抢购 →
          </ProButton>
          <span v-else class="pill">已售罄或已下架</span>
        </div>
      </section>
    </ProModal>

    <Feedback :message="error" :error="Boolean(error)" />
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import useUserStore from '@/store/modules/user'
import { listProducts } from '@/api/user/product'
import { displayMoney as money } from '@/utils/format'
import { saleDelay, useSaleRefresh } from '@/composables/useSaleRefresh'
import ProfileImage from '@/components/ProfileImage.vue'
import SpotlightCard from '@/components/SpotlightCard.vue'
import Feedback from '@/components/Feedback.vue'
import ProButton from '@/components/ProButton.vue'
import ProModal from '@/components/ProModal.vue'

defineOptions({ name: 'UserHome' })

const userStore = useUserStore()
const canBrowse = computed(() => userStore.can('member:Product'))
const liveList = { path: '/user/products', state: { filters: { status: 2 } } }
const { loading: initialLoad, pending, cached, remember } = useUserPage('home')
const featured = ref(cached?.featured ?? []),
  error = ref('')
const detail = ref(null)
const now = ref(Date.now())
const nextStart = ref(cached?.nextStart ?? null)
const hero = ref(null),
  heroVisible = ref(true)
let timer, observer
const currentFeatured = computed(() => featured.value[0] || null)
const countdownText = computed(() => {
  if (pending.value) return '—'
  if (featured.value.length) return `${featured.value.length} 件好物正在开抢`
  if (!nextStart.value) return '暂无正在开抢的商品'
  const left = Math.max(0, new Date(nextStart.value).getTime() - now.value)
  const hours = String(Math.floor(left / 3600000)).padStart(2, '0')
  const minutes = String(Math.floor((left % 3600000) / 60000)).padStart(2, '0')
  const seconds = String(Math.floor((left % 60000) / 1000)).padStart(2, '0')
  return `距离下一场开抢 ${hours}:${minutes}:${seconds}`
})

useSaleRefresh(
  () => !initialLoad.value,
  loadProducts,
  () => saleDelay(featured.value.length, nextStart.value)
)

async function loadProducts(signal) {
  try {
    const result = await listProducts({}, 1, false, signal)
    if (signal?.aborted) return
    error.value = ''
    featured.value = result.featured
    if (detail.value) {
      detail.value = featured.value.find((p) => p.id === detail.value.id) || { ...detail.value, remainingQuantity: 0 }
    }
    nextStart.value = result.nextStart
    remember({ featured: result.featured, nextStart: result.nextStart })
  } catch (e) {
    if (!signal) {
      featured.value = []
      nextStart.value = null
      detail.value = null
      remember(null)
      error.value = e.message
    }
  } finally {
    initialLoad.value = false
  }
}

onMounted(() => {
  loadProducts()
  observer = new IntersectionObserver(([entry]) => {
    heroVisible.value = entry.isIntersecting
  })
  observer.observe(hero.value)
  timer = setInterval(() => {
    if (document.hidden) return
    if (heroVisible.value && !featured.value.length && nextStart.value) now.value = Date.now()
  }, 1000)
})

onUnmounted(() => {
  observer.disconnect()
  clearInterval(timer)
})
</script>

<template>
  <aside v-if="!mobile" :class="panelClass"><slot :rail="false" /></aside>
  <template v-else>
    <aside :class="[panelClass, 'mobile-nav-rail']" aria-label="快速导航">
      <ProButton class="button nav-handle" aria-label="展开导航" aria-controls="mobile-nav" :aria-expanded="expanded"
        @click="openDrawer">
        <span aria-hidden="true">☰</span>
      </ProButton>
      <slot :rail="true" />
    </aside>
    <dialog id="mobile-nav" ref="drawer" class="nav-drawer" aria-label="导航菜单"
      @close="expanded = false" @click.self="drawer.close()">
      <aside :class="panelClass" @click="closeOnSelect">
        <ProButton class="button nav-close" aria-label="收起导航" autofocus>×</ProButton>
        <slot :rail="false" />
      </aside>
    </dialog>
  </template>
</template>

<script setup>
import { onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import ProButton from './ProButton.vue'

defineProps({ panelClass: String })
const viewport = window.matchMedia('(max-width: 780px)')
const mobile = ref(viewport.matches)
const drawer = ref(null)
const expanded = ref(false)
const route = useRoute()

function closeOnSelect(event) {
  if (event.target.closest('a, button, .el-menu-item') && drawer.value?.open) drawer.value.close()
}
function openDrawer() {
  if (drawer.value && !drawer.value.open) drawer.value.showModal()
  expanded.value = true
}
function resize() {
  expanded.value = false
  mobile.value = viewport.matches
}
watch(() => route.fullPath, () => drawer.value?.close())
viewport.addEventListener('change', resize)
onUnmounted(() => viewport.removeEventListener('change', resize))
</script>

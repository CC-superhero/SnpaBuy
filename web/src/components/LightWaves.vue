<template>
  <svg class="light-waves" viewBox="0 0 1000 440" preserveAspectRatio="none" aria-hidden="true" focusable="false">
    <defs>
      <linearGradient :id="gradient" gradientUnits="userSpaceOnUse" x1="0" x2="1000">
        <stop stop-color="#417aff" stop-opacity="0" />
        <stop offset=".3" stop-color="#4144ff" />
        <stop offset=".55" stop-color="#38dfff" />
        <stop offset=".78" stop-color="#9876ff" />
        <stop offset="1" stop-color="#68caff" />
      </linearGradient>
    </defs>
    <g fill="none" :stroke="'url(#' + gradient + ')'">
      <g class="wave-front">
        <path v-for="n in front" :key="n"
          :d="`M-100 365 C190 ${230 + n * 8} 340 ${590 - n * 7} 530 ${210 + n * 3} S830 ${-110 + n * 13} 1100 ${175 - n * 9}`" />
      </g>
      <g class="wave-back">
        <path v-for="n in back" :key="n"
          :d="`M-100 255 C220 ${680 - n * 10} 410 ${85 + n * 11} 600 ${267 - n * 6} S870 ${525 + n * 9} 1100 ${95 - n * 4}`" />
      </g>
    </g>
  </svg>
</template>

<script setup>
import { useId } from 'vue'

const { compact } = defineProps({ compact: Boolean })
const front = compact ? Array.from({ length: 16 }, (_, i) => 2 * i + 1) : 32
const back = compact ? Array.from({ length: 11 }, (_, i) => 2 * i + 1) : 21
const gradient = useId()
</script>

<template>
  <img
    src="/static/logo/logo-mp.png"
    alt="爪爪星球"
    :style="{
      width: typeof size === 'number' ? size + 'px' : size,
      height: typeof size === 'number' ? size + 'px' : size,
      objectFit: 'contain',
      borderRadius: '16px',
      display: 'block'
    }"
  />
</template>

<script setup>
defineProps({ size: { type: [Number, String], default: 72 } })
</script>

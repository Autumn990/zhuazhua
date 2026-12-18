<template>
  <img
    src="/static/logo/logo-web.png"
    alt="爪爪星球"
    :style="{
      height: typeof size === 'number' ? size + 'px' : size,
      width: 'auto',
      objectFit: 'contain',
      display: 'block'
    }"
  />
</template>

<script setup>
defineProps({ size: { type: [Number, String], default: 44 } })
</script>

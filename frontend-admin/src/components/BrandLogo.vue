<template>
  <img
    src="/static/logo/logo-admin.png"
    alt="爪爪星球 ADMIN"
    :style="{
      height: typeof size === 'number' ? size + 'px' : size,
      width: 'auto',
      objectFit: 'contain',
      display: 'block'
    }"
  />
</template>

<script setup>
defineProps({ size: { type: [Number, String], default: 40 } })
</script>

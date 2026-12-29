<template>
  <div v-if="modelValue" class="as-mask" @click.self="close">
    <div class="as-sheet">
      <div class="as-head">
        <strong>{{ mode === 'confirm' ? '确认配送地址' : '选择配送地址' }}</strong>
        <button class="as-close" aria-label="关闭" @click="close">✕</button>
      </div>

      <div v-if="mode === 'confirm' && summary" class="as-summary">
        <div style="min-width:0;flex:1">
          <div class="as-sum-title">{{ summary.title }}</div>
          <div v-if="summary.subtitle" class="muted" style="font-size:11px">{{ summary.subtitle }}</div>
        </div>
        <div v-if="summary.priceText" class="as-sum-price num">{{ summary.priceText }}</div>
      </div>

      <template v-if="!adding">
        <div v-if="addresses.length" class="as-list">
          <div
            v-for="a in addresses"
            :key="a.id"
            class="as-card"
            :class="{ selected: localSelectedId === a.id }"
            @click="onPick(a)"
          >
            <span class="as-dot" :class="{ on: localSelectedId === a.id }"></span>
            <div style="flex:1;min-width:0">
              <div class="as-line1">
                <strong>{{ a.receiver }}</strong>
                <span class="muted num">{{ a.receiverPhone }}</span>
                <span v-if="a.isDefault === 1" class="mp-tag green">默认</span>
                <span v-if="a.tag" class="mp-tag orange">{{ a.tag }}</span>
              </div>
              <div class="as-addr">{{ a.address }}</div>
            </div>
          </div>
        </div>
        <div v-else class="as-empty">
          <div class="muted" style="font-size:13px;margin-bottom:8px">还没有保存的收货地址</div>
          <button class="mp-btn mp-btn-primary mp-btn-sm" @click="openAdd">+ 添加收货地址</button>
        </div>

        <div class="as-tools">
          <button class="mp-btn mp-btn-soft mp-btn-sm" @click="openAdd">+ 新增地址</button>
          <router-link to="/pages/user/addresses" class="as-manage" @click="close">管理地址簿 ›</router-link>
        </div>

        <button
          v-if="mode === 'confirm'"
          class="mp-btn mp-btn-primary"
          style="width:100%;margin-top:12px"
          :disabled="!selectedAddr || submitting"
          @click="onConfirm"
        >{{ submitting ? '提交中...' : confirmText }}</button>
      </template>

      <template v-else>
        <div class="as-form">
          <input v-model="form.receiver" class="mp-input" maxlength="32" placeholder="收货人姓名" />
          <input v-model="form.receiverPhone" class="mp-input" maxlength="11" placeholder="11 位手机号" />
          <textarea v-model="form.address" class="mp-input as-textarea" rows="2" maxlength="128" placeholder="省市区、街道、门牌号或小区楼栋"></textarea>
          <div class="as-tags">
            <button
              v-for="t in quickTags"
              :key="t"
              type="button"
              class="as-tag-btn"
              :class="{ active: form.tag === t }"
              @click="form.tag = form.tag === t ? '' : t"
            >{{ t }}</button>
          </div>
          <label class="as-check">
            <input v-model="form.isDefault" type="checkbox" :true-value="1" :false-value="0" />
            <span>设为默认地址</span>
          </label>
        </div>
        <div class="as-foot-row">
          <button class="mp-btn mp-btn-soft" style="flex:1" @click="cancelAdd">返回</button>
          <button class="mp-btn mp-btn-primary" style="flex:1.6" :disabled="saving" @click="onSaveNew">
            {{ saving ? '保存中...' : '保存并使用' }}
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import http, { toast } from '@/utils/request'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  addresses: { type: Array, default: () => [] },
  selectedId: { type: [Number, String, null], default: null },
  mode: { type: String, default: 'confirm' },
  confirmText: { type: String, default: '确认地址并提交' },
  submitting: { type: Boolean, default: false },
  summary: { type: Object, default: null },
})

const emit = defineEmits(['update:modelValue', 'select', 'confirm', 'refresh'])

const quickTags = ['家', '公司', '学校', '救助点']
const adding = ref(false)
const saving = ref(false)
const localSelectedId = ref(null)
const form = reactive({ receiver: '', receiverPhone: '', address: '', tag: '', isDefault: 1 })

const selectedAddr = computed(() => props.addresses.find((a) => a.id === localSelectedId.value) || null)

function syncSelection() {
  if (props.selectedId && props.addresses.some((a) => a.id === props.selectedId)) {
    localSelectedId.value = props.selectedId
  } else {
    const def = props.addresses.find((a) => a.isDefault === 1) || props.addresses[0]
    localSelectedId.value = def ? def.id : null
  }
}

watch(() => props.modelValue, (open) => {
  if (open) {
    syncSelection()
    adding.value = props.addresses.length === 0
  }
})
watch(() => props.addresses, () => syncSelection(), { deep: true })

function close() {
  adding.value = false
  emit('update:modelValue', false)
}

function openAdd() {
  Object.assign(form, {
    receiver: '',
    receiverPhone: '',
    address: '',
    tag: '',
    isDefault: props.addresses.length === 0 ? 1 : 0,
  })
  adding.value = true
}

function cancelAdd() {
  if (props.addresses.length === 0) return close()
  adding.value = false
}

function onPick(addr) {
  localSelectedId.value = addr.id
  emit('select', addr)
  if (props.mode === 'select') {
    emit('update:modelValue', false)
  }
}

async function onSaveNew() {
  if (!form.receiver.trim()) return toast('请填写收货人')
  if (!/^1[3-9]\d{9}$/.test(form.receiverPhone.trim())) return toast('请填写正确的 11 位手机号')
  if (!form.address.trim()) return toast('请填写收货地址')
  saving.value = true
  try {
    const created = await http.post('/api/addresses', {
      receiver: form.receiver.trim(),
      receiverPhone: form.receiverPhone.trim(),
      address: form.address.trim(),
      tag: form.tag || null,
      isDefault: form.isDefault,
    })
    toast('已保存地址')
    adding.value = false
    emit('refresh')
    if (created?.id) {
      localSelectedId.value = created.id
      emit('select', created)
      if (props.mode === 'select') {
        emit('update:modelValue', false)
      }
    }
  } finally {
    saving.value = false
  }
}

function onConfirm() {
  if (!selectedAddr.value) return toast('请选择配送地址')
  emit('confirm', selectedAddr.value)
}
</script>

<style scoped>
.as-mask {
  position: fixed; inset: 0; background: rgba(25, 28, 25, 0.45);
  display: flex; align-items: flex-end; justify-content: center; z-index: 200;
}
.as-sheet {
  width: 100%; max-width: 396px; max-height: 78vh; overflow-y: auto;
  background: #fff; border-radius: 20px 20px 0 0; padding: 16px 14px 20px;
}
.as-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; font-size: 16px; }
.as-close { border: none; background: transparent; font-size: 16px; color: var(--color-text-muted); cursor: pointer; padding: 4px; }
.as-summary {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  padding: 10px 12px; border-radius: 12px; background: var(--color-primary-soft); margin-bottom: 12px;
}
.as-sum-title { font-size: 13px; font-weight: 700; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.as-sum-price { font-size: 17px; font-weight: 800; color: var(--color-primary); flex-shrink: 0; }
.as-list { display: flex; flex-direction: column; gap: 8px; max-height: 260px; overflow-y: auto; }
.as-card {
  display: flex; align-items: flex-start; gap: 10px; padding: 11px 12px;
  border-radius: 12px; border: 1.5px solid var(--color-border-default); background: var(--color-bg-subtle); cursor: pointer;
}
.as-card.selected { border-color: var(--color-primary); background: #FFF9F2; }
.as-dot {
  margin-top: 3px; width: 15px; height: 15px; border-radius: 50%; flex-shrink: 0;
  border: 2px solid var(--color-border-strong); background: #fff; position: relative;
}
.as-dot.on { border-color: var(--color-primary); }
.as-dot.on::after { content: ''; position: absolute; inset: 2.5px; border-radius: 50%; background: var(--color-primary); }
.as-line1 { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; font-size: 13px; margin-bottom: 3px; }
.as-addr { font-size: 12px; color: var(--color-text-secondary); line-height: 1.45; word-break: break-word; }
.as-empty { text-align: center; padding: 20px 10px; border: 1px dashed var(--color-border-default); border-radius: 12px; }
.as-tools {
  display: flex; align-items: center; justify-content: space-between;
  margin-top: 10px; padding-top: 10px; border-top: 1px dashed var(--color-border-default);
}
.as-manage { font-size: 12px; color: var(--color-text-secondary); }
.as-form { display: flex; flex-direction: column; gap: 9px; }
.as-textarea { resize: none; font-family: inherit; }
.as-tags { display: flex; gap: 8px; flex-wrap: wrap; }
.as-tag-btn {
  padding: 4px 11px; border-radius: 999px; font-size: 12px; cursor: pointer;
  border: 1px solid var(--color-border-default); background: #fff; color: var(--color-text-secondary);
}
.as-tag-btn.active { background: var(--color-primary-soft); border-color: var(--color-primary); color: var(--color-primary); font-weight: 600; }
.as-check { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; color: var(--color-text-secondary); }
.as-foot-row { display: flex; gap: 10px; margin-top: 14px; }
</style>

<template>
  <div v-if="modelValue" class="apm-mask" @click.self="close">
    <div class="apm-box" role="dialog" aria-modal="true">
      <div class="apm-head">
        <h3>{{ mode === 'confirm' ? '确认配送地址并提交' : '选择配送地址' }}</h3>
        <button class="apm-close" aria-label="关闭" @click="close">✕</button>
      </div>

      <div v-if="mode === 'confirm' && summary" class="apm-summary">
        <div class="apm-sum-main">
          <strong>{{ summary.title }}</strong>
          <div v-if="summary.subtitle" class="muted" style="font-size:12px">{{ summary.subtitle }}</div>
        </div>
        <div v-if="summary.priceText" class="apm-sum-price num">{{ summary.priceText }}</div>
      </div>

      <!-- 地址列表视图 -->
      <template v-if="!adding">
        <div v-if="addresses.length" class="apm-list">
          <div
            v-for="a in addresses"
            :key="a.id"
            class="apm-card"
            :class="{ selected: localSelectedId === a.id }"
            @click="onPick(a)"
          >
            <div class="apm-radio">
              <span class="apm-dot" :class="{ on: localSelectedId === a.id }"></span>
            </div>
            <div class="apm-info">
              <div class="apm-line1">
                <strong>{{ a.receiver }}</strong>
                <span class="muted num">{{ a.receiverPhone }}</span>
                <span v-if="a.isDefault === 1" class="tag tag-green">默认</span>
                <span v-if="a.tag" class="tag tag-orange">{{ a.tag }}</span>
              </div>
              <div class="apm-addr">{{ a.address }}</div>
            </div>
          </div>
        </div>
        <div v-else class="apm-empty">
          <p class="muted" style="margin:0 0 10px">还没有保存的收货地址</p>
          <button class="btn btn-primary btn-sm" @click="openAdd">+ 添加收货地址</button>
        </div>

        <div class="apm-list-tools">
          <button class="btn btn-soft btn-sm" @click="openAdd">+ 新增收货地址</button>
          <router-link to="/profile?tab=addresses" class="apm-manage-link" @click="close">管理地址簿 ›</router-link>
        </div>

        <div v-if="mode === 'confirm'" class="apm-foot">
          <button class="btn btn-outline" @click="close">取消</button>
          <button
            class="btn btn-primary"
            :disabled="!selectedAddr || submitting"
            @click="onConfirm"
          >{{ submitting ? '提交中...' : confirmText }}</button>
        </div>
      </template>

      <!-- 新增地址视图 -->
      <template v-else>
        <div class="apm-form">
          <div class="apm-field">
            <label>收货人</label>
            <input v-model="form.receiver" class="input" maxlength="32" placeholder="收货人姓名" />
          </div>
          <div class="apm-field">
            <label>手机号</label>
            <input v-model="form.receiverPhone" class="input" maxlength="11" placeholder="11 位手机号" />
          </div>
          <div class="apm-field">
            <label>详细地址</label>
            <textarea v-model="form.address" class="textarea" rows="2" maxlength="128" placeholder="省市区、街道、门牌号或小区楼栋"></textarea>
          </div>
          <div class="apm-field">
            <label>地址标签（可选）</label>
            <div class="apm-tags">
              <button
                v-for="t in quickTags"
                :key="t"
                type="button"
                class="apm-tag-btn"
                :class="{ active: form.tag === t }"
                @click="form.tag = form.tag === t ? '' : t"
              >{{ t }}</button>
            </div>
          </div>
          <label class="apm-check">
            <input v-model="form.isDefault" type="checkbox" :true-value="1" :false-value="0" />
            <span>设为默认地址</span>
          </label>
        </div>
        <div class="apm-foot">
          <button class="btn btn-outline" @click="cancelAdd">返回列表</button>
          <button class="btn btn-primary" :disabled="saving" @click="onSaveNew">
            {{ saving ? '保存中...' : '保存并使用' }}
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import http, { toast } from '@/api/http'
import { useModalBehavior } from '@/utils/modal'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  addresses: { type: Array, default: () => [] },
  selectedId: { type: [Number, String, null], default: null },
  mode: { type: String, default: 'confirm' },
  confirmText: { type: String, default: '确认并提交订单' },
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

watch(() => props.addresses, () => {
  syncSelection()
}, { deep: true })

function close() {
  adding.value = false
  emit('update:modelValue', false)
}

useModalBehavior(computed(() => props.modelValue), close)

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
  if (!form.receiver.trim()) return toast('请填写收货人姓名')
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
    toast('已保存收货地址')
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
.apm-mask {
  position: fixed; inset: 0; background: rgba(25, 28, 25, 0.45);
  display: flex; align-items: center; justify-content: center; z-index: 1200; padding: 16px;
}
.apm-box {
  width: 100%; max-width: 500px; max-height: 86vh; overflow-y: auto;
  background: #fff; border-radius: var(--radius-lg); padding: 20px 22px;
  box-shadow: var(--shadow-lg);
}
.apm-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.apm-head h3 { margin: 0; font-size: 17px; }
.apm-close {
  border: none; background: transparent; font-size: 16px; cursor: pointer;
  color: var(--color-text-muted); padding: 4px 6px;
}
.apm-close:hover { color: var(--color-text-primary); }
.apm-summary {
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  padding: 10px 14px; border-radius: var(--radius-md); background: var(--color-primary-soft);
  margin-bottom: 14px;
}
.apm-sum-main strong { display: block; font-size: 14px; }
.apm-sum-price { font-size: 18px; font-weight: 800; color: var(--color-primary); flex-shrink: 0; }
.apm-list { display: flex; flex-direction: column; gap: 10px; max-height: 300px; overflow-y: auto; padding-right: 2px; }
.apm-card {
  display: flex; align-items: flex-start; gap: 12px; padding: 12px 14px;
  border-radius: var(--radius-md); border: 1.5px solid var(--color-border-default);
  background: var(--color-bg-subtle); cursor: pointer; transition: all var(--transition-fast);
}
.apm-card:hover { border-color: var(--color-primary); }
.apm-card.selected { border-color: var(--color-primary); background: #FFF9F2; }
.apm-radio { padding-top: 3px; }
.apm-dot {
  display: block; width: 16px; height: 16px; border-radius: 50%;
  border: 2px solid var(--color-border-strong); background: #fff; position: relative;
}
.apm-dot.on { border-color: var(--color-primary); }
.apm-dot.on::after {
  content: ''; position: absolute; inset: 2.5px; border-radius: 50%; background: var(--color-primary);
}
.apm-info { flex: 1; min-width: 0; }
.apm-line1 { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 14px; margin-bottom: 4px; }
.apm-addr { font-size: 13px; color: var(--color-text-secondary); line-height: 1.5; word-break: break-word; }
.apm-empty { text-align: center; padding: 24px 12px; border: 1px dashed var(--color-border-default); border-radius: var(--radius-md); }
.apm-list-tools {
  display: flex; align-items: center; justify-content: space-between;
  margin-top: 12px; padding-top: 10px; border-top: 1px dashed var(--color-border-default);
}
.apm-manage-link { font-size: 12px; color: var(--color-text-secondary); }
.apm-manage-link:hover { color: var(--color-primary); }
.apm-form { display: flex; flex-direction: column; gap: 12px; }
.apm-field label { display: block; font-size: 12px; color: var(--color-text-secondary); margin-bottom: 4px; }
.apm-tags { display: flex; gap: 8px; flex-wrap: wrap; }
.apm-tag-btn {
  padding: 4px 12px; border-radius: 999px; font-size: 12px; cursor: pointer;
  border: 1px solid var(--color-border-default); background: #fff; color: var(--color-text-secondary);
}
.apm-tag-btn.active { background: var(--color-primary-soft); border-color: var(--color-primary); color: var(--color-primary); font-weight: 600; }
.apm-check { display: inline-flex; align-items: center; gap: 6px; font-size: 13px; color: var(--color-text-secondary); cursor: pointer; }
.apm-foot { display: flex; justify-content: flex-end; gap: 10px; margin-top: 16px; }
</style>

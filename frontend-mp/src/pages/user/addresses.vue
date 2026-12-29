<template>
  <div class="mp-page addr-page">
    <div v-if="!editing">
      <div class="row-between" style="margin-bottom:12px">
        <strong style="font-size:15px">我的收货地址</strong>
        <button class="mp-btn mp-btn-primary mp-btn-sm" @click="openForm()">+ 新增地址</button>
      </div>

      <div v-if="list.length" class="addr-list">
        <div v-for="a in list" :key="a.id" class="mp-card addr-item">
          <div class="a-line1">
            <strong>{{ a.receiver }}</strong>
            <span class="muted num">{{ a.receiverPhone }}</span>
            <span v-if="a.isDefault === 1" class="mp-tag green">默认</span>
            <span v-if="a.tag" class="mp-tag orange">{{ a.tag }}</span>
          </div>
          <div class="a-detail">{{ a.address }}</div>
          <div class="a-ops">
            <button v-if="a.isDefault !== 1" class="op-link" @click="setDefault(a)">设为默认</button>
            <span v-else class="muted" style="font-size:12px">默认配送地址</span>
            <div style="display:flex;gap:12px">
              <button class="op-link" @click="openForm(a)">编辑</button>
              <button class="op-link danger" @click="remove(a)">删除</button>
            </div>
          </div>
        </div>
      </div>
      <div v-else class="empty">暂无收货地址，抢购或下单前可先添加</div>
    </div>

    <div v-else class="mp-card">
      <div class="row-between" style="margin-bottom:12px">
        <strong style="font-size:15px">{{ form.id ? '编辑收货地址' : '新增收货地址' }}</strong>
        <button class="op-link" @click="editing = false">返回</button>
      </div>
      <div class="form-col">
        <label>收货人<input v-model="form.receiver" class="mp-input" maxlength="32" placeholder="收货人姓名" /></label>
        <label>手机号<input v-model="form.receiverPhone" class="mp-input" maxlength="11" placeholder="11 位手机号" /></label>
        <label>详细地址<textarea v-model="form.address" class="mp-input" rows="3" maxlength="128" placeholder="省市区、街道、小区楼栋门牌号"></textarea></label>
        <div class="tag-row">
          <button
            v-for="tg in ['家','公司','学校','救助点']"
            :key="tg"
            type="button"
            class="tg-btn"
            :class="{ active: form.tag === tg }"
            @click="form.tag = form.tag === tg ? '' : tg"
          >{{ tg }}</button>
        </div>
        <label class="chk-row">
          <input v-model="form.isDefault" type="checkbox" :true-value="1" :false-value="0" />
          <span>设为默认收货地址</span>
        </label>
        <button class="mp-btn mp-btn-primary" style="margin-top:6px" :disabled="saving" @click="save">
          {{ saving ? '保存中...' : '保存地址' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { getToken, toast } from '@/utils/request'

const router = useRouter()
const list = ref([])
const editing = ref(false)
const saving = ref(false)
const form = reactive({ id: null, receiver: '', receiverPhone: '', address: '', tag: '', isDefault: 0 })

async function load() {
  if (!getToken()) {
    toast('请先登录')
    return router.replace('/pages/user/login')
  }
  list.value = (await http.get('/api/addresses')) || []
}

function openForm(row = null) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      receiver: row.receiver || '',
      receiverPhone: row.receiverPhone || '',
      address: row.address || '',
      tag: row.tag || '',
      isDefault: row.isDefault === 1 ? 1 : 0,
    })
  } else {
    Object.assign(form, {
      id: null,
      receiver: '',
      receiverPhone: '',
      address: '',
      tag: '',
      isDefault: list.value.length === 0 ? 1 : 0,
    })
  }
  editing.value = true
}

async function save() {
  if (!form.receiver.trim()) return toast('请填写收货人')
  if (!/^1[3-9]\d{9}$/.test(form.receiverPhone.trim())) return toast('请填写正确的 11 位手机号')
  if (!form.address.trim()) return toast('请填写收货地址')
  saving.value = true
  try {
    const payload = {
      receiver: form.receiver.trim(),
      receiverPhone: form.receiverPhone.trim(),
      address: form.address.trim(),
      tag: form.tag || null,
      isDefault: form.isDefault,
    }
    if (form.id) {
      await http.put(`/api/addresses/${form.id}`, payload)
      toast('已更新地址')
    } else {
      await http.post('/api/addresses', payload)
      toast('已添加地址')
    }
    editing.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function setDefault(a) {
  await http.post(`/api/addresses/${a.id}/default`)
  toast('已设为默认')
  await load()
}

async function remove(a) {
  if (!window.confirm(`确认删除「${a.receiver}」的收货地址吗？`)) return
  await http.delete(`/api/addresses/${a.id}`)
  toast('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.addr-list { display: flex; flex-direction: column; gap: 10px; }
.a-line1 { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; font-size: 14px; margin-bottom: 5px; }
.a-detail { font-size: 13px; color: var(--color-text-secondary); line-height: 1.5; word-break: break-word; }
.a-ops {
  display: flex; align-items: center; justify-content: space-between;
  margin-top: 10px; padding-top: 9px; border-top: 1px solid var(--color-border-default);
}
.op-link { border: none; background: transparent; padding: 0; font-size: 12px; color: var(--color-primary); cursor: pointer; font-weight: 600; }
.op-link.danger { color: var(--color-danger); }
.form-col { display: flex; flex-direction: column; gap: 10px; }
.form-col label { display: flex; flex-direction: column; gap: 4px; font-size: 12px; color: var(--color-text-secondary); }
.form-col label.chk-row { flex-direction: row; align-items: center; gap: 6px; }
.tag-row { display: flex; gap: 8px; flex-wrap: wrap; }
.tg-btn {
  padding: 4px 12px; border-radius: 999px; font-size: 12px; cursor: pointer;
  border: 1px solid var(--color-border-default); background: #fff; color: var(--color-text-secondary);
}
.tg-btn.active { background: var(--color-primary-soft); border-color: var(--color-primary); color: var(--color-primary); font-weight: 600; }
</style>

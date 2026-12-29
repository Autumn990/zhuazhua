<template>
  <div class="mp-page">
    <div class="mp-card">
      <textarea v-model="form.content" class="pub-ta" maxlength="2000" rows="6" placeholder="记录一下毛孩子今天的新技能或温暖瞬间..."></textarea>
      <div class="muted" style="text-align:right;font-size:11px;margin-top:4px">{{ form.content.length }}/2000</div>
      <div class="pub-imgs">
        <div v-for="(img, i) in form.images" :key="img" class="pub-img" :class="{ cover: form.cover === img }">
          <img :src="img" alt="" />
          <span class="pub-del" @click="removeImage(i)">×</span>
          <span class="pub-cover" @click="form.cover = img">{{ form.cover === img ? '★ 封面' : '设为封面' }}</span>
        </div>
        <label v-if="form.images.length < 9" class="add-pic-slot" :class="{ disabled: uploading }">
          <input type="file" accept="image/*" multiple hidden :disabled="uploading" @change="onPickImages" />
          <span style="font-size:22px;color:var(--color-primary)">📷</span>
          <small style="color:var(--color-primary);font-size:11px">{{ uploading ? '上传中…' : '+ 添加图片' }}</small>
        </label>
      </div>
      <div class="muted" style="font-size:11px;margin-top:6px">已选 {{ form.images.length }}/9 张 · 列表只展示封面图，详情页展示全部</div>
    </div>

    <div class="mp-card">
      <strong style="font-size:13px">🏷️ 选择话题</strong>
      <div class="topic-row">
        <span v-for="t in topics" :key="t" class="t-pill" :class="{ active: form.topic === t }" @click="form.topic = t">#{{ t }}</span>
      </div>
    </div>

    <div class="mp-card row-between">
      <span style="font-size:13px">📍 添加位置</span>
      <select v-model="form.city" class="loc-in" aria-label="选择城市">
        <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
          <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
        </optgroup>
      </select>
    </div>

    <button class="mp-btn mp-btn-primary" style="margin-top:6px" :disabled="submitting || uploading" @click="submit">
      {{ submitting ? '发布中...' : '发布动态' }}
    </button>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { getUser, toast } from '@/utils/request'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'

const router = useRouter()
const topics = ['领养日记', '同城救助', '毛孩子日常', '科学养宠']
const userCity = normalizeCity(getUser()?.city)
const form = reactive({ content: '', city: ALL_CITIES.includes(userCity) ? userCity : '上海', topic: '领养日记', images: [], cover: '' })
const uploading = ref(false)
const submitting = ref(false)

async function onPickImages(e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  const remain = 9 - form.images.length
  if (remain <= 0) return toast('最多上传 9 张图片')
  if (files.length > remain) toast(`最多上传 9 张图片，已为你选取前 ${remain} 张`)
  uploading.value = true
  try {
    for (const file of files.slice(0, remain)) {
      if (file.type && !file.type.startsWith('image/')) { toast('仅支持图片文件'); continue }
      if (file.size > 5 * 1024 * 1024) { toast('单张图片不能超过 5MB'); continue }
      const fd = new FormData()
      fd.append('file', file)
      const url = await http.post('/api/upload', fd)
      form.images.push(url)
      if (!form.cover) form.cover = url
    }
  } finally {
    uploading.value = false
  }
}
function removeImage(i) {
  const [removed] = form.images.splice(i, 1)
  if (form.cover === removed) form.cover = form.images[0] || ''
}

async function submit() {
  if (submitting.value) return
  if (!form.content.trim()) return toast('请输入动态内容')
  if (uploading.value) return toast('图片上传中，请稍候')
  submitting.value = true
  try {
    await http.post('/api/posts', {
      content: form.content, city: form.city, topic: form.topic,
      images: form.images, cover: form.cover || form.images[0] || '',
    })
    toast('发布成功')
    router.replace('/pages/community/index')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.pub-ta { width: 100%; border: none; outline: none; resize: none; font-size: 14px; line-height: 1.7; background: transparent; }
.pub-imgs { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px; }
.pub-img { position: relative; width: 82px; height: 82px; border-radius: 12px; overflow: hidden; border: 2px solid transparent; }
.pub-img.cover { border-color: var(--color-primary); }
.pub-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pub-del {
  position: absolute; top: 2px; right: 2px; width: 20px; height: 20px; line-height: 18px; text-align: center;
  border-radius: 50%; background: rgba(0, 0, 0, .55); color: #fff; font-size: 14px;
}
.pub-cover {
  position: absolute; left: 0; right: 0; bottom: 0; padding: 2px 0; text-align: center;
  background: rgba(0, 0, 0, .55); color: #fff; font-size: 10px;
}
.pub-img.cover .pub-cover { background: var(--color-primary); font-weight: 700; }
.add-pic-slot {
  width: 82px; height: 82px; border-radius: 12px; border: 1.5px dashed #f4cfa9; background: #FFF8F0;
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px;
}
.add-pic-slot.disabled { opacity: .6; }
.topic-row { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
.t-pill { padding: 5px 12px; border-radius: 999px; background: #FCE9D7; color: #C97024; font-size: 12px; cursor: pointer; }
.t-pill.active { background: var(--color-primary); color: #fff; font-weight: 600; }
.loc-in { border: none; outline: none; text-align: right; text-align-last: right; color: var(--color-brand-green); font-size: 13px; background: transparent; width: 140px; max-width: 60%; }
</style>

import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/pages/index/index' },
  { path: '/pages/index/index', component: () => import('@/pages/index/index.vue'), meta: { title: '爪爪星球', tab: true } },
  { path: '/pages/search/index', component: () => import('@/pages/search/index.vue'), meta: { title: '搜索' } },
  { path: '/pages/pet/list', component: () => import('@/pages/pet/list.vue'), meta: { title: '宠物领养', tab: true } },
  { path: '/pages/pet/detail', component: () => import('@/pages/pet/detail.vue'), meta: { title: '宠物详情' } },
  { path: '/pages/pet/notice', component: () => import('@/pages/pet/notice.vue'), meta: { title: '领养须知' } },
  { path: '/pages/pet/publish', component: () => import('@/pages/pet/publish.vue'), meta: { title: '发布送养' } },
  { path: '/pages/pet/favorites', component: () => import('@/pages/pet/favorites.vue'), meta: { title: '我的收藏' } },
  { path: '/pages/adoption/form', component: () => import('@/pages/adoption/form.vue'), meta: { title: '领养申请' } },
  { path: '/pages/adoption/progress', component: () => import('@/pages/adoption/progress.vue'), meta: { title: '领养进度' } },
  { path: '/pages/flash/index', component: () => import('@/pages/flash/index.vue'), meta: { title: '公益抢购', tab: true } },
  { path: '/pages/flash/detail', component: () => import('@/pages/flash/detail.vue'), meta: { title: '商品详情' } },
  { path: '/pages/flash/result', component: () => import('@/pages/flash/result.vue'), meta: { title: '抢购结果' } },
  { path: '/pages/supply/index', component: () => import('@/pages/supply/index.vue'), meta: { title: '宠物用品' } },
  { path: '/pages/supply/detail', component: () => import('@/pages/supply/detail.vue'), meta: { title: '用品详情' } },
  { path: '/pages/supply/orders', component: () => import('@/pages/supply/orders.vue'), meta: { title: '用品订单' } },
  { path: '/pages/order/list', component: () => import('@/pages/order/list.vue'), meta: { title: '公益订单' } },
  { path: '/pages/community/index', component: () => import('@/pages/community/index.vue'), meta: { title: '同城社区', tab: true } },
  { path: '/pages/community/detail', component: () => import('@/pages/community/detail.vue'), meta: { title: '动态详情' } },
  { path: '/pages/community/publish', component: () => import('@/pages/community/publish.vue'), meta: { title: '发布动态' } },
  { path: '/pages/user/home', component: () => import('@/pages/user/home.vue'), meta: { title: '用户主页' } },
  { path: '/pages/user/follows', component: () => import('@/pages/user/follows.vue'), meta: { title: '关注列表' } },
  { path: '/pages/user/profile', component: () => import('@/pages/user/profile.vue'), meta: { title: '个人中心', tab: true } },
  { path: '/pages/user/sign', component: () => import('@/pages/user/sign.vue'), meta: { title: '每日签到' } },
  { path: '/pages/user/edit', component: () => import('@/pages/user/edit.vue'), meta: { title: '编辑资料' } },
  { path: '/pages/user/messages', component: () => import('@/pages/user/messages.vue'), meta: { title: '消息中心' } },
  { path: '/pages/user/my-pets', component: () => import('@/pages/user/my-pets.vue'), meta: { title: '我的发布' } },
  { path: '/pages/user/login', component: () => import('@/pages/user/login.vue'), meta: { title: '登录' } },
  { path: '/:pathMatch(.*)*', redirect: '/pages/index/index' },
]

export default createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

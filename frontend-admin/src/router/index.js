import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import AdminLayout from '@/layout/AdminLayout.vue'

const platformOnlyPaths = new Set(['/platform/certs', '/platform/users', '/platform/audit-logs'])
const sharedPaths = new Set(['/community'])

const routes = [
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue'), meta: { title: '管理员登录' } },
  {
    path: '/',
    component: AdminLayout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('@/views/Dashboard.vue'), meta: { title: '工作台', sub: '运营概览' } },
      { path: 'pets', name: 'Pets', component: () => import('@/views/Pets.vue'), meta: { title: '宠物管理', sub: '档案列表' } },
      { path: 'pets/new', name: 'PetNew', component: () => import('@/views/PetEdit.vue'), meta: { title: '宠物管理', sub: '新增宠物', active: '/pets' } },
      { path: 'pets/:id/edit', name: 'PetEdit', component: () => import('@/views/PetEdit.vue'), meta: { title: '宠物管理', sub: '编辑宠物', active: '/pets' } },
      { path: 'pet-reviews', name: 'PetReviews', component: () => import('@/views/PetReviews.vue'), meta: { title: '送养审核', sub: '用户发布审核' } },
      { path: 'adoptions', name: 'Adoptions', component: () => import('@/views/Adoptions.vue'), meta: { title: '领养申请', sub: '审核列表' } },
      { path: 'adoptions/:id', name: 'AdoptionDetail', component: () => import('@/views/AdoptionDetail.vue'), meta: { title: '领养申请', sub: '审核详情', active: '/adoptions' } },
      { path: 'notice', name: 'Notice', component: () => import('@/views/Notice.vue'), meta: { title: '领养须知', sub: '版本管理' } },
      { path: 'products', name: 'Products', component: () => import('@/views/Products.vue'), meta: { title: '公益商品', sub: '商品管理' } },
      { path: 'activities', name: 'Activities', component: () => import('@/views/Activities.vue'), meta: { title: '抢购活动', sub: '活动列表' } },
      { path: 'orders', name: 'Orders', component: () => import('@/views/Orders.vue'), meta: { title: '订单管理', sub: '发货与状态' } },
      { path: 'supply-orders', name: 'SupplyOrders', component: () => import('@/views/SupplyOrders.vue'), meta: { title: '用品订单', sub: '宠物用品发货' } },
      { path: 'community', name: 'Community', component: () => import('@/views/Community.vue'), meta: { title: '社区管理', sub: '内容治理' } },
      { path: 'users', name: 'Users', component: () => import('@/views/Users.vue'), meta: { title: '用户管理', sub: '往来用户' } },
      { path: 'stats', name: 'Stats', component: () => import('@/views/Stats.vue'), meta: { title: '数据统计', sub: '趋势与分布' } },
      { path: 'settings', name: 'Settings', component: () => import('@/views/Settings.vue'), meta: { title: '救助站设置', sub: '资料与认证' } },
      { path: 'platform/certs', name: 'PlatformCerts', component: () => import('@/views/PlatformCerts.vue'), meta: { title: '平台治理', sub: '机构认证审批' } },
      { path: 'platform/users', name: 'PlatformUsers', component: () => import('@/views/PlatformUsers.vue'), meta: { title: '平台治理', sub: '全站用户治理' } },
      { path: 'platform/audit-logs', name: 'PlatformAuditLogs', component: () => import('@/views/PlatformAuditLogs.vue'), meta: { title: '平台治理', sub: '操作审计日志' } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.path !== '/login' && !auth.isLoggedIn) {
    return '/login'
  }
  if (to.path === '/login') {
    return true
  }
  const isPlatform = auth.user?.role === 'PLATFORM_ADMIN'
  if (isPlatform && !platformOnlyPaths.has(to.path) && !sharedPaths.has(to.path)) {
    return '/platform/certs'
  }
  if (!isPlatform && platformOnlyPaths.has(to.path)) {
    return '/dashboard'
  }
  return true
})

export default router

import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', component: () => import('@/views/Home.vue') },
  { path: '/pets', component: () => import('@/views/Pets.vue') },
  { path: '/pets/publish', component: () => import('@/views/PetPublish.vue') },
  { path: '/pets/:id', component: () => import('@/views/PetDetail.vue') },
  { path: '/my-pets', component: () => import('@/views/MyPets.vue') },
  { path: '/mall', component: () => import('@/views/Mall.vue') },
  { path: '/mall/activities/:id', component: () => import('@/views/ActivityDetail.vue') },
  { path: '/supplies', component: () => import('@/views/Supplies.vue') },
  { path: '/supplies/orders', component: () => import('@/views/SupplyOrders.vue') },
  { path: '/supplies/:id', component: () => import('@/views/SupplyDetail.vue') },
  { path: '/community', component: () => import('@/views/Community.vue') },
  { path: '/community/:id', component: () => import('@/views/PostDetail.vue') },
  { path: '/profile', component: () => import('@/views/Profile.vue') },
  { path: '/login', component: () => import('@/views/Login.vue') },
  { path: '/search', component: () => import('@/views/Search.vue') },
  { path: '/users/:id/follows', component: () => import('@/views/Follows.vue') },
  { path: '/users/:id', component: () => import('@/views/UserHome.vue') },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

export default createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(_to, _from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0 }
  },
})

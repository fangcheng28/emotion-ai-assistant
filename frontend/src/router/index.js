import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/utils/auth'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/AuthView.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    name: 'Workspace',
    component: () => import('@/views/WorkspaceView.vue')
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：未登录自动拦截到 /login，已登录访问 /login 自动进入主页
router.beforeEach((to) => {
  const hasToken = !!getToken()
  if (!to.meta.public && !hasToken) {
    return '/login'
  }
  if (to.path === '/login' && hasToken) {
    return '/'
  }
  return true
})

export default router

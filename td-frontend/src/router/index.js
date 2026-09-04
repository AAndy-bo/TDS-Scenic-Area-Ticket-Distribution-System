import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/utils/auth'
import menuConfig from '@/menu'

// 由菜单配置生成业务子路由; M2 起逐步把业务页替换占位骨架
const businessViewMap = {
  scenic: () => import('@/views/ScenicManage.vue'),
  product: () => import('@/views/ProductManage.vue'),
  channel: () => import('@/views/ChannelManage.vue'),
  price: () => import('@/views/PriceManage.vue'),
  stock: () => import('@/views/StockManage.vue'),
  // M3: 订单 / 票码核销 / 结算
  order: () => import('@/views/OrderManage.vue'),
  ticket: () => import('@/views/TicketManage.vue'),
  settle: () => import('@/views/SettleManage.vue'),
  // M4: 报表看板(后端 /api/report/*)
  stats: () => import('@/views/ReportManage.vue'),
  // M5: AI 智能模块(知识库 / 智能客服 / 智能问数 / AI 报告)
  kb: () => import('@/views/ai/KnowledgeBase.vue'),
  'ai-chat': () => import('@/views/ai/Chat.vue'),
  'ai-ask': () => import('@/views/ai/Query.vue'),
  'ai-report': () => import('@/views/ai/Report.vue')
}
const businessRoutes = menuConfig.map((m) => ({
  path: m.path,
  name: m.name,
  component: businessViewMap[m.name] || (() => import('@/views/Placeholder.vue')),
  meta: m.meta
}))

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/index.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: () => import('@/layout/index.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页看板', icon: 'Odometer', roles: ['ADMIN', 'OPERATOR', 'CHANNEL'] }
      },
      // 用户管理使用真实页(M1), 其余业务页暂用占位骨架
      {
        path: 'user',
        name: 'user',
        component: () => import('@/views/UserManage.vue'),
        meta: { title: '用户管理', icon: 'User', roles: ['ADMIN'] }
      },
      ...businessRoutes.filter((r) => r.name !== 'dashboard' && r.name !== 'user'),
      // 未知路径：品牌化 404（保留侧边栏并提供返回入口），不再静默重定向到看板
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: () => import('@/views/NotFound.vue'),
        meta: { title: '页面不存在' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫: 未登录跳登录
router.beforeEach((to) => {
  const token = getToken()
  if (!to.meta.public && !token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router

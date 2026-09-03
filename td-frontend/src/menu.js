// 菜单/路由配置(M0 骨架; M1 按角色过滤)
// 与规格书 7.1 路由树对齐, 17 个业务页 = 21 路由 - login - profile, 合并 stock/log 与 settle/payment 弹窗
const menuConfig = [
  {
    path: '/dashboard',
    name: 'dashboard',
    meta: { title: '首页看板', icon: 'Odometer', roles: ['ADMIN', 'OPERATOR', 'CHANNEL'] }
  },
  {
    path: '/scenic',
    name: 'scenic',
    meta: { title: '景区管理', icon: 'Location', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/product',
    name: 'product',
    meta: { title: '产品管理', icon: 'Goods', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/channel',
    name: 'channel',
    meta: { title: '渠道商管理', icon: 'OfficeBuilding', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/price',
    name: 'price',
    meta: { title: '渠道分销价', icon: 'Money', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/stock',
    name: 'stock',
    meta: { title: '库存中心', icon: 'Box', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/order',
    name: 'order',
    meta: { title: '订单管理', icon: 'List', roles: ['ADMIN', 'OPERATOR', 'CHANNEL'] }
  },
  {
    path: '/ticket',
    name: 'ticket',
    meta: { title: '票码核销', icon: 'Tickets', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/settle',
    name: 'settle',
    // 渠道需查看并确认自己的结算单(后端 confirm 接口仅 CHANNEL)
    meta: { title: '结算管理', icon: 'Money', roles: ['ADMIN', 'OPERATOR', 'CHANNEL'] }
  },
  {
    path: '/stats',
    name: 'stats',
    meta: { title: '报表看板', icon: 'DataLine', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/ai/kb',
    name: 'kb',
    meta: { title: '知识库管理', icon: 'Files', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/ai/chat',
    name: 'ai-chat',
    meta: { title: '智能客服', icon: 'ChatDotRound', roles: ['ADMIN', 'OPERATOR', 'CHANNEL'] }
  },
  {
    path: '/ai/query',
    name: 'ai-ask',
    meta: { title: '智能问数', icon: 'Search', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/ai/report',
    name: 'ai-report',
    meta: { title: 'AI 报告', icon: 'Document', roles: ['ADMIN', 'OPERATOR'] }
  },
  {
    path: '/user',
    name: 'user',
    meta: { title: '用户管理', icon: 'User', roles: ['ADMIN'] }
  }
]

export default menuConfig

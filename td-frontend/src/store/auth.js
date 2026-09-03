import { defineStore } from 'pinia'
import { getToken, getUser, setToken, setUser, removeToken } from '@/utils/auth'

// 登录态 store(M1 登录后填充; M0 仅骨架)
export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: getToken(),
    user: getUser()
  }),
  getters: {
    roles: (state) => (state.user && state.user.roles) || [],
    username: (state) => (state.user && state.user.username) || ''
  },
  actions: {
    setAuth(token, user) {
      this.token = token
      this.user = user
      setToken(token)
      setUser(user)
    },
    logout() {
      removeToken()
      this.token = ''
      this.user = null
    }
  }
})

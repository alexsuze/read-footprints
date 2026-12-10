import { defineStore } from 'pinia'
import http from '../api/http'
import { authToken, clearSession, loadSession, saveSession } from '../services/session'

// 登入狀態（規劃書 4.1）
export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: loadSession().user || null,
    pendingCount: 0, // 管理員用：待核准人數
    categoryPendingCount: 0 // 管理員用：待審核分類申請數（2026-12-10）
  }),
  getters: {
    loggedIn: () => !!authToken(),
    isAdmin: (s) => !!s.user?.admin,
    // 側邊欄「設定」徽章：待核准使用者 + 待審核分類申請
    settingsBadge: (s) => s.pendingCount + s.categoryPendingCount
  },
  actions: {
    // 待核准 / 停用時後端回 403，錯誤往外丟給登入頁顯示
    async login (credential) {
      const { data } = await http.post('/auth/google', { credential })
      saveSession(data.token, data.user)
      this.user = data.user
    },
    // 清掉通行證並重新載入，所有頁面資料一起歸零
    logout () {
      clearSession()
      window.location.hash = '#/login'
      window.location.reload()
    },
    // 個人設定更新後（例如報表欄位）同步到瀏覽器裡存的登入資料
    setUser (user) {
      this.user = user
      saveSession(authToken(), user)
    },
    async refreshUser () {
      const { data } = await http.get('/auth/me', { silent: true })
      this.setUser(data)
    },
    // 自動延長登入：通行證剩不到 15 天時後端會發新的，有在用就不會被登出
    async renewToken () {
      const { data } = await http.post('/auth/renew', null, { silent: true })
      if (data.token) saveSession(data.token, this.user)
    },
    async loadPending () {
      if (!this.isAdmin) return
      const [users, requests] = await Promise.all([
        http.get('/admin/users', { silent: true }),
        http.get('/category-requests/pending', { silent: true })
      ])
      this.pendingCount = users.data.filter(u => u.status === 'pending').length
      this.categoryPendingCount = requests.data.length
    }
  }
})

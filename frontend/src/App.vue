<template>
  <div id="app">
    <header v-if="!hideNav" class="site-top">
      <div class="site-top-inner">
        <router-link to="/" class="brand">片单</router-link>
        <nav class="top-nav">
          <router-link to="/">首页</router-link>
          <router-link to="/personal">我的</router-link>
          <router-link v-if="isAdmin || isEditor" to="/admin">管理</router-link>
        </nav>
        <div class="top-actions">
          <template v-if="!isLoggedIn">
            <router-link to="/login" class="link-btn">登录</router-link>
            <router-link to="/register" class="link-btn primary">注册</router-link>
          </template>
          <template v-else>
            <span class="user-label">{{ username }}</span>
            <button type="button" class="link-btn" @click="logout">退出</button>
          </template>
        </div>
      </div>
    </header>

    <router-view />

    <AiChat v-if="!hideNav && isLoggedIn" :key="username" />
  </div>
</template>

<script>
import AiChat from './components/AiChat.vue'

export default {
  name: 'App',
  components: { AiChat },
  data() {
    return {
      isLoggedIn: !!localStorage.getItem('token'),
      username: localStorage.getItem('username') || '',
      role: localStorage.getItem('role') || ''
    }
  },
  computed: {
    hideNav() {
      return this.$route.meta?.hideNav === true
    },
    isAdmin() {
      return this.role === 'ADMIN'
    },
    isEditor() {
      return this.role === 'EDITOR'
    }
  },
  watch: {
    $route() {
      this.refreshAuth()
    }
  },
  mounted() {
    window.addEventListener('storage', this.refreshAuth)
  },
  beforeUnmount() {
    window.removeEventListener('storage', this.refreshAuth)
  },
  methods: {
    refreshAuth() {
      this.isLoggedIn = !!localStorage.getItem('token')
      this.username = localStorage.getItem('username') || ''
      this.role = localStorage.getItem('role') || ''
    },
    logout() {
      localStorage.removeItem('token')
      localStorage.removeItem('username')
      localStorage.removeItem('role')
      // 💡 撕掉 AI 的记忆 (你这里原来就加了，非常好！)
      localStorage.removeItem('dify_session_id')
      this.refreshAuth()
      this.$router.push('/login')
    }
  }
}
</script>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
  background-color: #f6f4ef;
  color: #222;
}

#app {
  min-height: 100vh;
}

.site-top {
  background: #2d6a5a;
  color: #fff;
  box-shadow: 0 1px 0 rgba(0, 0, 0, 0.08);
}

.site-top-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
  height: 52px;
  display: flex;
  align-items: center;
  gap: 28px;
}

.brand {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: #fff !important;
  text-decoration: none;
}

.top-nav {
  display: flex;
  gap: 8px;
  flex: 1;
}

.top-nav a {
  color: rgba(255, 255, 255, 0.88);
  text-decoration: none;
  font-size: 14px;
  padding: 6px 12px;
  border-radius: 4px;
}

.top-nav a.router-link-active {
  background: rgba(255, 255, 255, 0.15);
  color: #fff;
}

.top-nav a:hover {
  background: rgba(255, 255, 255, 0.12);
}

.top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-label {
  font-size: 13px;
  opacity: 0.9;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.link-btn {
  background: transparent;
  border: none;
  color: rgba(255, 255, 255, 0.9);
  font-size: 13px;
  cursor: pointer;
  text-decoration: none;
  padding: 6px 10px;
  border-radius: 4px;
}

.link-btn:hover {
  background: rgba(255, 255, 255, 0.12);
}

.link-btn.primary {
  background: #e8f5e9;
  color: #1b5e20;
}

.link-btn.primary:hover {
  background: #fff;
}
</style>

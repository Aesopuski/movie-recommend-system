<template>
  <div class="auth-page">
    <section class="auth-shell">
      <aside class="auth-showcase" aria-label="系统能力预览">
        <div class="brand-mark">MR</div>
        <p class="eyebrow">Movie Recommend System</p>
        <h1>智能电影推荐工作台</h1>
        <p class="showcase-copy">
          结合用户评分、题材偏好、年代筛选和 Dify 对话工作流，让推荐结果更贴近每一次观影需求。
        </p>

        <div class="signal-list">
          <div class="signal-row">
            <span>当前推荐策略</span>
            <strong>高分优先</strong>
          </div>
          <div class="signal-row">
            <span>候选池状态</span>
            <strong>已同步</strong>
          </div>
          <div class="signal-row">
            <span>对话推荐</span>
            <strong>Dify 工作流</strong>
          </div>
        </div>

        <div class="movie-stack" aria-hidden="true">
          <div class="movie-item">
            <span class="poster poster-a"></span>
            <div>
              <strong>剧情 / 悬疑</strong>
              <small>按口味重排结果</small>
            </div>
            <b>9.1</b>
          </div>
          <div class="movie-item">
            <span class="poster poster-b"></span>
            <div>
              <strong>科幻 / 冒险</strong>
              <small>结合年代偏好</small>
            </div>
            <b>8.8</b>
          </div>
        </div>
      </aside>

      <main class="auth-card">
        <div class="form-head">
          <span class="form-kicker">欢迎回来</span>
          <h2>登录账号</h2>
          <p>进入首页推荐、智能问答和后台管理功能。</p>
        </div>

        <el-form
          ref="formRef"
          :model="loginForm"
          :rules="rules"
          label-position="top"
          hide-required-asterisk
          @submit.prevent="handleLogin"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model.trim="loginForm.username"
              placeholder="请输入用户名"
              prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="loginForm.password"
              type="password"
              placeholder="请输入密码"
              prefix-icon="Lock"
              show-password
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>
          <el-button
            class="submit-button"
            type="primary"
            native-type="submit"
            :loading="loading"
          >
            登录
          </el-button>
        </el-form>

        <p class="switch-link">
          还没有账号？
          <router-link to="/register">立即注册</router-link>
        </p>
      </main>
    </section>
  </div>
</template>

<script>
import { authAPI } from '../api/api.js'
import { ElMessage } from 'element-plus'

export default {
  name: 'Login',
  data() {
    return {
      loginForm: {
        username: '',
        password: ''
      },
      rules: {
        username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      },
      loading: false
    }
  },
  methods: {
    async handleLogin() {
      const valid = await this.$refs.formRef.validate().catch(() => false)
      if (!valid) return

      this.loading = true
      try {
        const res = await authAPI.login(this.loginForm)
        if (res.data.success) {
          const user = res.data.user || {}
          localStorage.setItem('token', res.data.token)
          localStorage.setItem('username', this.loginForm.username)
          localStorage.setItem('role', user.role || '')
          ElMessage.success('登录成功')

          if (!user.preferenceTags) {
            this.$router.push('/onboarding')
          } else {
            this.$router.push('/')
          }
        } else {
          ElMessage.error(res.data.message || '登录失败')
        }
      } catch (error) {
        ElMessage.error('登录失败，请检查用户名和密码')
      } finally {
        this.loading = false
      }
    }
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 32px;
  background: #edf3ef;
  color: #1d2b28;
}

.auth-shell {
  width: min(1080px, 100%);
  min-height: 640px;
  display: grid;
  grid-template-columns: 1.08fr 0.92fr;
  overflow: hidden;
  border: 1px solid #d8e3dd;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 24px 70px rgba(28, 48, 43, 0.16);
}

.auth-showcase {
  position: relative;
  padding: 48px;
  background: linear-gradient(145deg, #17352e 0%, #226651 62%, #333545 100%);
  color: #fff;
}

.brand-mark {
  width: 54px;
  height: 54px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #f0b25b;
  color: #17352e;
  font-weight: 900;
  font-size: 20px;
}

.eyebrow,
.form-kicker {
  margin: 24px 0 10px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.72);
}

.auth-showcase h1 {
  margin: 0;
  max-width: 430px;
  font-size: 38px;
  line-height: 1.18;
  font-weight: 800;
}

.showcase-copy {
  max-width: 460px;
  margin: 18px 0 0;
  color: rgba(255, 255, 255, 0.78);
  line-height: 1.8;
}

.signal-list {
  margin-top: 42px;
  border-top: 1px solid rgba(255, 255, 255, 0.18);
}

.signal-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.18);
  color: rgba(255, 255, 255, 0.72);
}

.signal-row strong {
  color: #fff;
  font-size: 15px;
}

.movie-stack {
  display: grid;
  gap: 14px;
  margin-top: 34px;
}

.movie-item {
  display: grid;
  grid-template-columns: 46px 1fr auto;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
}

.poster {
  width: 42px;
  height: 56px;
  border-radius: 4px;
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.18);
}

.poster-a {
  background: linear-gradient(160deg, #f0b25b, #d95e4f);
}

.poster-b {
  background: linear-gradient(160deg, #7db9c9, #2e7060);
}

.movie-item strong,
.movie-item b {
  color: #fff;
}

.movie-item small {
  display: block;
  margin-top: 4px;
  color: rgba(255, 255, 255, 0.66);
}

.auth-card {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 54px;
}

.form-head {
  margin-bottom: 30px;
}

.form-kicker {
  display: inline-block;
  margin: 0 0 10px;
  color: #23775f;
  font-weight: 700;
}

.form-head h2 {
  margin: 0;
  font-size: 30px;
  color: #1b2b27;
}

.form-head p {
  margin: 12px 0 0;
  color: #687873;
  line-height: 1.7;
}

.submit-button {
  width: 100%;
  height: 44px;
  margin-top: 4px;
  font-weight: 700;
}

.switch-link {
  margin: 24px 0 0;
  text-align: center;
  color: #687873;
}

.switch-link a {
  color: #23775f;
  font-weight: 700;
  text-decoration: none;
}

.switch-link a:hover {
  text-decoration: underline;
}

:deep(.el-form-item__label) {
  color: #33443f;
  font-weight: 700;
}

:deep(.el-input__wrapper) {
  min-height: 44px;
  border-radius: 8px;
  box-shadow: 0 0 0 1px #d8e3dd inset;
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #23775f inset, 0 0 0 3px rgba(35, 119, 95, 0.12);
}

:deep(.el-button--primary) {
  --el-button-bg-color: #23775f;
  --el-button-border-color: #23775f;
  --el-button-hover-bg-color: #1e654f;
  --el-button-hover-border-color: #1e654f;
  --el-button-active-bg-color: #174d3e;
  --el-button-active-border-color: #174d3e;
}

@media (max-width: 860px) {
  .auth-page {
    padding: 18px;
  }

  .auth-shell {
    grid-template-columns: 1fr;
    min-height: auto;
  }

  .auth-showcase {
    padding: 32px;
  }

  .auth-showcase h1 {
    font-size: 30px;
  }

  .auth-card {
    padding: 34px 28px;
  }
}
</style>

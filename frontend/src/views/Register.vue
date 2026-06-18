<template>
  <div class="auth-page">
    <section class="auth-shell">
      <aside class="auth-showcase" aria-label="注册流程预览">
        <div class="brand-mark">MR</div>
        <p class="eyebrow">New Viewer Profile</p>
        <h1>创建账号后完善你的观影画像</h1>
        <p class="showcase-copy">
          注册完成后可以选择偏好标签，系统会结合收藏、浏览、影评和智能问答逐步优化推荐结果。
        </p>

        <div class="step-list">
          <div class="step-row">
            <span>01</span>
            <strong>创建基础账号</strong>
          </div>
          <div class="step-row">
            <span>02</span>
            <strong>选择题材偏好</strong>
          </div>
          <div class="step-row">
            <span>03</span>
            <strong>获得个性推荐</strong>
          </div>
        </div>

        <div class="preference-strip" aria-hidden="true">
          <span>剧情</span>
          <span>科幻</span>
          <span>悬疑</span>
          <span>喜剧</span>
        </div>
      </aside>

      <main class="auth-card">
        <div class="form-head">
          <span class="form-kicker">开始使用</span>
          <h2>注册账号</h2>
          <p>设置用户名和密码，之后即可进入偏好设置。</p>
        </div>

        <el-form
          ref="formRef"
          :model="registerForm"
          :rules="rules"
          label-position="top"
          hide-required-asterisk
          @submit.prevent="handleRegister"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model.trim="registerForm.username"
              placeholder="请输入 2-20 位用户名"
              prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="registerForm.password"
              type="password"
              placeholder="请输入至少 6 位密码"
              prefix-icon="Lock"
              show-password
              autocomplete="new-password"
            />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input
              v-model="registerForm.confirmPassword"
              type="password"
              placeholder="请再次输入密码"
              prefix-icon="Lock"
              show-password
              autocomplete="new-password"
              @keyup.enter="handleRegister"
            />
          </el-form-item>
          <el-button
            class="submit-button"
            type="primary"
            native-type="submit"
            :loading="loading"
          >
            注册
          </el-button>
        </el-form>

        <p class="switch-link">
          已有账号？
          <router-link to="/login">立即登录</router-link>
        </p>
      </main>
    </section>
  </div>
</template>

<script>
import { authAPI } from '../api/api.js'
import { ElMessage } from 'element-plus'

export default {
  name: 'Register',
  data() {
    const validateConfirmPassword = (rule, value, callback) => {
      if (value !== this.registerForm.password) {
        callback(new Error('两次输入的密码不一致'))
      } else {
        callback()
      }
    }
    return {
      registerForm: {
        username: '',
        password: '',
        confirmPassword: ''
      },
      rules: {
        username: [
          { required: true, message: '请输入用户名', trigger: 'blur' },
          { min: 2, max: 20, message: '用户名长度为 2-20 个字符', trigger: 'blur' }
        ],
        password: [
          { required: true, message: '请输入密码', trigger: 'blur' },
          { min: 6, max: 32, message: '密码长度为 6-32 个字符', trigger: 'blur' }
        ],
        confirmPassword: [
          { required: true, message: '请确认密码', trigger: 'blur' },
          { validator: validateConfirmPassword, trigger: ['blur', 'change'] }
        ]
      },
      loading: false
    }
  },
  methods: {
    async handleRegister() {
      const valid = await this.$refs.formRef.validate().catch(() => false)
      if (!valid) return

      this.loading = true
      try {
        const { username, password } = this.registerForm
        const res = await authAPI.register({ username, password })
        if (res.data.success) {
          ElMessage.success('注册成功，请登录')
          this.$router.push('/login')
        } else {
          ElMessage.error(res.data.message || '注册失败')
        }
      } catch (error) {
        ElMessage.error('注册失败，请稍后重试')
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
  padding: 48px;
  background: linear-gradient(145deg, #17352e 0%, #226651 60%, #3a3144 100%);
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

.step-list {
  margin-top: 42px;
  border-top: 1px solid rgba(255, 255, 255, 0.18);
}

.step-row {
  display: grid;
  grid-template-columns: 48px 1fr;
  align-items: center;
  gap: 16px;
  padding: 18px 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.18);
}

.step-row span {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: rgba(240, 178, 91, 0.18);
  color: #ffd79c;
  font-weight: 800;
}

.step-row strong {
  color: #fff;
}

.preference-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 34px;
}

.preference-strip span {
  padding: 8px 14px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  color: rgba(255, 255, 255, 0.82);
  font-size: 13px;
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

<template>
  <div class="personal-page">
    <div class="page-head inner">
      <div>
        <h1>个人中心</h1>
        <p class="sub">管理论坛资料、观影记录和推荐偏好</p>
      </div>
      <router-link class="home-link" to="/">返回首页</router-link>
    </div>

    <div class="content inner">
      <el-tabs v-model="activeTab" @tab-click="handleTabClick">
        <el-tab-pane label="个人信息" name="profile">
          <section class="profile-layout">
            <aside class="profile-card">
              <div class="avatar-wrap">
                <img v-if="userInfo.avatar" :src="userInfo.avatar" alt="用户头像" />
                <span v-else>{{ avatarInitial }}</span>
              </div>
              <h2>{{ userInfo.nickname || userInfo.username || '电影用户' }}</h2>
              <p class="username">@{{ userInfo.username || 'user' }}</p>
              <el-tag class="role-tag" effect="dark">{{ roleLabel(userInfo.role) }}</el-tag>
              <p class="signature">{{ userInfo.signature || '这个人还没有写论坛签名。' }}</p>

              <div class="profile-meta">
                <div>
                  <span>注册时间</span>
                  <strong>{{ formatDate(userInfo.createTime) || '暂无' }}</strong>
                </div>
                <div>
                  <span>最近登录</span>
                  <strong>{{ formatDate(userInfo.lastLoginTime) || '暂无' }}</strong>
                </div>
              </div>
            </aside>

            <main class="profile-main">
              <div class="stats-row">
                <div class="stat-card">
                  <span>收藏</span>
                  <strong>{{ userInfo.favoriteCount || 0 }}</strong>
                </div>
                <div class="stat-card">
                  <span>看过</span>
                  <strong>{{ userInfo.historyCount || 0 }}</strong>
                </div>
                <div class="stat-card">
                  <span>评论</span>
                  <strong>{{ userInfo.reviewCount || 0 }}</strong>
                </div>
                <div class="stat-card">
                  <span>黑名单</span>
                  <strong>{{ userInfo.blacklistCount || 0 }}</strong>
                </div>
              </div>

              <el-form
                ref="profileFormRef"
                :model="userInfo"
                :rules="profileRules"
                label-position="top"
                class="profile-form"
              >
                <div class="form-section">
                  <h3>基础资料</h3>
                  <div class="form-grid">
                    <el-form-item label="用户名">
                      <el-input v-model="userInfo.username" disabled />
                    </el-form-item>
                    <el-form-item label="论坛昵称" prop="nickname">
                      <el-input v-model.trim="userInfo.nickname" maxlength="30" show-word-limit />
                    </el-form-item>
                    <el-form-item label="头像链接" prop="avatar">
                      <el-input v-model.trim="userInfo.avatar" placeholder="https://..." />
                    </el-form-item>
                    <el-form-item label="角色">
                      <el-input :model-value="roleLabel(userInfo.role)" disabled />
                    </el-form-item>
                    <el-form-item label="性别">
                      <el-select v-model="userInfo.gender" placeholder="请选择">
                        <el-option label="保密" value="SECRET" />
                        <el-option label="男" value="MALE" />
                        <el-option label="女" value="FEMALE" />
                        <el-option label="其他" value="OTHER" />
                      </el-select>
                    </el-form-item>
                    <el-form-item label="生日">
                      <el-date-picker
                        v-model="userInfo.birthday"
                        type="date"
                        value-format="YYYY-MM-DD"
                        placeholder="选择生日"
                        style="width: 100%"
                      />
                    </el-form-item>
                  </div>
                </div>

                <div class="form-section">
                  <h3>联系方式</h3>
                  <div class="form-grid">
                    <el-form-item label="邮箱" prop="email">
                      <el-input v-model.trim="userInfo.email" placeholder="name@example.com" />
                    </el-form-item>
                    <el-form-item label="手机号" prop="phone">
                      <el-input v-model.trim="userInfo.phone" maxlength="20" />
                    </el-form-item>
                    <el-form-item label="所在地区">
                      <el-input v-model.trim="userInfo.location" placeholder="例如：广州" maxlength="50" />
                    </el-form-item>
                    <el-form-item label="职业身份">
                      <el-input v-model.trim="userInfo.occupation" placeholder="学生 / 影迷 / 影评人" maxlength="50" />
                    </el-form-item>
                    <el-form-item label="个人网站" prop="website" class="form-wide">
                      <el-input v-model.trim="userInfo.website" placeholder="https://..." />
                    </el-form-item>
                  </div>
                </div>

                <div class="form-section">
                  <h3>社区资料</h3>
                  <el-form-item label="论坛签名">
                    <el-input
                      v-model="userInfo.signature"
                      maxlength="80"
                      show-word-limit
                      placeholder="一句话展示你的观影态度"
                    />
                  </el-form-item>
                  <el-form-item label="个人简介">
                    <el-input
                      v-model="userInfo.bio"
                      type="textarea"
                      :rows="4"
                      maxlength="300"
                      show-word-limit
                      placeholder="写写你的观影口味、喜欢的导演、常看的电影类型等"
                    />
                  </el-form-item>
                  <el-form-item label="推荐偏好标签">
                    <el-input
                      v-model.trim="userInfo.preferenceTags"
                      placeholder="例如：科幻,悬疑,剧情"
                    />
                  </el-form-item>
                </div>

                <div class="form-actions">
                  <el-button type="primary" :loading="profileSaving" @click="saveProfile">保存资料</el-button>
                  <el-button @click="loadProfile(true)">重新载入</el-button>
                </div>
              </el-form>
            </main>
          </section>
        </el-tab-pane>

        <el-tab-pane label="观影历史" name="history">
          <div class="movie-grid" v-if="historyList.length > 0">
            <MovieCard v-for="m in historyList" :key="'h-' + m.id" :movie="m" @open="goDetail" />
          </div>
          <p v-else class="empty-tip">暂无观影历史</p>
        </el-tab-pane>

        <el-tab-pane label="我的收藏" name="favorites">
          <div class="movie-grid" v-if="favorites.length > 0">
            <MovieCard v-for="m in favorites" :key="'f-' + m.id" :movie="m" @open="goDetail" />
          </div>
          <p v-else class="empty-tip">暂无收藏</p>
        </el-tab-pane>

        <el-tab-pane label="数据统计" name="charts">
          <div class="charts-container">
            <div class="chart-item">
              <h3>个人题材偏好</h3>
              <div id="genreChart" style="height:350px"></div>
            </div>
            <div class="chart-item">
              <h3>个人评分分布</h3>
              <div id="scoreChart" style="height:350px"></div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="我的评论" name="reviews">
          <div v-if="myReviews.length > 0" class="review-list">
            <div v-for="r in myReviews" :key="`${r.movieId}-${r.watchTime}`" class="review-item">
              <h4 @click="$router.push({ name: 'MovieDetail', params: { id: String(r.movieId) } })">
                《{{ r.movieTitle }}》
              </h4>
              <p>{{ r.comment }}</p>
              <span>打分：{{ r.rating || '未评分' }} | {{ formatDateTime(r.watchTime) }}</span>
            </div>
          </div>
          <p v-else class="empty-tip">你还没有发表过评论</p>
        </el-tab-pane>

        <el-tab-pane label="黑名单" name="blacklist">
          <div class="movie-grid" v-if="blacklist.length > 0">
            <MovieCard v-for="m in blacklist" :key="'b-' + m.id" :movie="m" @open="goDetail" />
          </div>
          <p v-else class="empty-tip">你的排雷记录很干净</p>
        </el-tab-pane>

        <el-tab-pane v-if="canViewReports" label="我的举报" name="reports">
          <div class="reports-head">
            <div>
              <h3>举报处理状态</h3>
              <p>这里会显示你作为认证影评人提交过的评论举报，以及管理员的处理结果。</p>
            </div>
            <el-button :loading="reportLoading" @click="loadMyReports(true)">刷新</el-button>
          </div>

          <el-table
            v-loading="reportLoading"
            :data="myReports"
            border
            class="report-table"
            empty-text="暂无举报记录"
          >
            <el-table-column label="状态" width="140">
              <template #default="scope">
                <el-tag :type="reportStatusType(scope.row.status)">
                  {{ scope.row.statusText || reportStatusText(scope.row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="movieTitle" label="电影" width="180" />
            <el-table-column prop="authorName" label="被举报用户" width="130" />
            <el-table-column prop="comment" label="被举报评论" min-width="220" show-overflow-tooltip />
            <el-table-column prop="reason" label="举报原因" min-width="220" show-overflow-tooltip />
            <el-table-column label="提交时间" width="180">
              <template #default="scope">
                {{ formatDateTime(scope.row.createTime) || '暂无' }}
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="影评人认证" name="critic">
          <div class="critic-container">
            <div v-if="userInfo.role === 'PROFESSIONAL'" class="critic-card success-card">
              <h3>专业影评人认证成功</h3>
              <p>你已获得认证影评人身份，可以在评论区提交违规评论举报，协助维护社区讨论质量。</p>
            </div>

            <div v-else-if="criticStatus === 1" class="critic-card warning-card">
              <h3>影评人申请审核中</h3>
              <p>你的申请已提交，管理员会结合历史评论质量进行审核。</p>
              <div class="reason-preview" v-if="criticApplyReason">
                <strong>申请理由</strong>
                <p>{{ criticApplyReason }}</p>
              </div>
            </div>

            <div v-else class="critic-card default-card">
              <h3>申请成为认证影评人</h3>
              <p class="description">
                认证后会在社区评论中展示专业身份，并获得举报违规评论的权限。
              </p>

              <div v-if="criticStatus === 3" class="critic-alert error-alert">
                上次申请未通过，建议补充更详细的影评内容后再提交。
              </div>

              <el-form label-position="top" class="critic-form">
                <el-form-item label="申请理由">
                  <el-input
                    type="textarea"
                    :rows="4"
                    placeholder="请说明你的电影相关经历、评论习惯或申请理由"
                    v-model="applyReasonInput"
                  />
                </el-form-item>
                <el-button
                  type="success"
                  class="submit-btn"
                  @click="submitCriticApplication"
                  :disabled="applyReasonInput.trim().length < 5"
                >
                  提交认证申请
                </el-button>
              </el-form>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script>
import MovieCard from '../components/MovieCard.vue'
import * as echarts from 'echarts'
import { movieAPI, statsAPI, userAPI } from '../api/api.js'

export default {
  name: 'Personal',
  components: { MovieCard },
  data() {
    const websiteValidator = (rule, value, callback) => {
      if (!value || /^https?:\/\/.+/i.test(value)) {
        callback()
      } else {
        callback(new Error('请输入以 http:// 或 https:// 开头的网址'))
      }
    }

    return {
      activeTab: 'profile',
      favorites: [],
      historyList: [],
      myReviews: [],
      myReports: [],
      blacklist: [],
      criticStatus: 0,
      criticApplyReason: '',
      applyReasonInput: '',
      reportLoading: false,
      profileSaving: false,
      userInfo: this.emptyUserInfo(),
      profileRules: {
        nickname: [
          { required: true, message: '请填写论坛昵称', trigger: 'blur' },
          { min: 2, max: 30, message: '昵称长度为 2-30 个字符', trigger: 'blur' }
        ],
        email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
        phone: [{ pattern: /^[0-9+\-\s]{0,20}$/, message: '手机号格式不正确', trigger: 'blur' }],
        website: [{ validator: websiteValidator, trigger: 'blur' }]
      }
    }
  },
  computed: {
    avatarInitial() {
      const name = this.userInfo.nickname || this.userInfo.username || 'U'
      return name.slice(0, 1).toUpperCase()
    },
    canViewReports() {
      return this.userInfo.role === 'PROFESSIONAL' || this.userInfo.role === 'ADMIN'
    }
  },
  mounted() {
    this.loadAllData()
  },
  methods: {
    emptyUserInfo() {
      return {
        username: localStorage.getItem('username') || '',
        nickname: localStorage.getItem('username') || '',
        role: localStorage.getItem('role') || 'USER',
        email: '',
        avatar: '',
        gender: 'SECRET',
        birthday: '',
        phone: '',
        location: '',
        occupation: '',
        website: '',
        signature: '',
        bio: '',
        preferenceTags: '',
        createTime: '',
        updateTime: '',
        lastLoginTime: '',
        favoriteCount: 0,
        historyCount: 0,
        reviewCount: 0,
        blacklistCount: 0
      }
    },
    async loadAllData() {
      try {
        const [profileRes, favRes, histRes, revRes, blackRes, statusRes] = await Promise.all([
          userAPI.getProfile(),
          userAPI.getFavorites(),
          userAPI.getHistory(),
          userAPI.getMyReviews(),
          userAPI.getBlacklist(),
          userAPI.getCriticStatus()
        ])

        this.applyProfile(profileRes.data?.data || {})
        this.favorites = favRes.data || []
        this.historyList = histRes.data || []
        this.myReviews = Array.isArray(revRes.data) ? revRes.data : []
        this.blacklist = blackRes.data || []

        if (statusRes?.data?.success) {
          this.criticStatus = statusRes.data.criticStatus || 0
          this.criticApplyReason = statusRes.data.criticApplyReason || ''
          this.userInfo.role = statusRes.data.role || this.userInfo.role
          localStorage.setItem('role', this.userInfo.role)
        }

        if (this.canViewReports) {
          await this.loadMyReports()
        }
      } catch (e) {
        console.error('加载个人中心数据失败', e)
        this.$message.error('个人中心数据加载失败')
      }
    },
    async loadProfile(showMessage = false) {
      try {
        const res = await userAPI.getProfile()
        if (res.data.success) {
          this.applyProfile(res.data.data || {})
          if (showMessage) {
            this.$message.success('个人资料已刷新')
          }
        } else {
          this.$message.error(res.data.message || '获取个人资料失败')
        }
      } catch (e) {
        this.$message.error('获取个人资料失败')
      }
    },
    applyProfile(profile) {
      this.userInfo = {
        ...this.emptyUserInfo(),
        ...profile,
        nickname: profile.nickname || profile.username || localStorage.getItem('username') || '',
        gender: profile.gender || 'SECRET',
        birthday: this.normalizeDate(profile.birthday)
      }
      if (this.userInfo.username) localStorage.setItem('username', this.userInfo.username)
      if (this.userInfo.role) localStorage.setItem('role', this.userInfo.role)
      this.criticStatus = this.userInfo.criticStatus || this.criticStatus || 0
      this.criticApplyReason = this.userInfo.criticApplyReason || this.criticApplyReason || ''
    },
    goDetail(movie) {
      if (movie && movie.id) {
        this.$router.push({ name: 'MovieDetail', params: { id: String(movie.id) } })
      }
    },
    handleTabClick(tab) {
      if (tab.paneName === 'charts') {
        this.$nextTick(() => {
          this.initCharts()
        })
      } else if (tab.paneName === 'profile') {
        this.loadProfile()
      } else if (tab.paneName === 'reports') {
        this.loadMyReports()
      }
    },
    async loadMyReports(showMessage = false) {
      if (!this.canViewReports || this.reportLoading) return

      this.reportLoading = true
      try {
        const res = await movieAPI.getMyReports()
        if (res.data.success) {
          this.myReports = Array.isArray(res.data.data) ? res.data.data : []
          if (showMessage) {
            this.$message.success('举报记录已刷新')
          }
        } else {
          this.$message.error(res.data.message || '获取举报记录失败')
        }
      } catch (e) {
        this.$message.error('获取举报记录失败')
      } finally {
        this.reportLoading = false
      }
    },
    async saveProfile() {
      const valid = await this.$refs.profileFormRef.validate().catch(() => false)
      if (!valid || this.profileSaving) return

      this.profileSaving = true
      try {
        const payload = {
          nickname: this.userInfo.nickname,
          email: this.userInfo.email,
          avatar: this.userInfo.avatar,
          gender: this.userInfo.gender,
          birthday: this.userInfo.birthday,
          phone: this.userInfo.phone,
          location: this.userInfo.location,
          occupation: this.userInfo.occupation,
          website: this.userInfo.website,
          signature: this.userInfo.signature,
          bio: this.userInfo.bio,
          preferenceTags: this.userInfo.preferenceTags
        }
        const res = await userAPI.updateProfile(payload)
        if (res.data.success) {
          this.applyProfile(res.data.data || {})
          this.$message.success(res.data.message || '个人信息已保存')
        } else {
          this.$message.error(res.data.message || '保存失败')
        }
      } catch (e) {
        this.$message.error('保存失败，请稍后重试')
      } finally {
        this.profileSaving = false
      }
    },
    async submitCriticApplication() {
      if (this.applyReasonInput.trim().length < 5) {
        this.$message.warning('申请理由不能少于 5 个字')
        return
      }
      try {
        const res = await userAPI.applyCritic({ reason: this.applyReasonInput })
        if (res.data.success) {
          this.$message.success(res.data.message)
          this.applyReasonInput = ''
          this.loadAllData()
        } else {
          this.$message.error(res.data.message)
        }
      } catch (e) {
        this.$message.error('提交申请失败')
      }
    },
    async initCharts() {
      const genreDom = document.getElementById('genreChart')
      const scoreDom = document.getElementById('scoreChart')
      if (!genreDom || !scoreDom) return

      const genreChart = echarts.init(genreDom)
      const scoreChart = echarts.init(scoreDom)
      const [gRes, sRes] = await Promise.all([
        statsAPI.getPersonalGenre(),
        statsAPI.getPersonalScore()
      ])

      genreChart.setOption({
        tooltip: { trigger: 'item' },
        legend: { bottom: '5%', left: 'center' },
        series: [{
          name: '电影题材',
          type: 'pie',
          radius: ['40%', '70%'],
          itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 2 },
          label: { show: false, position: 'center' },
          emphasis: { label: { show: true, fontSize: 18, fontWeight: 'bold' } },
          data: gRes.data
        }]
      })

      scoreChart.setOption({
        xAxis: {
          type: 'category',
          data: sRes.data.map(item => item.scoreLevel),
          axisLabel: { color: '#666' }
        },
        yAxis: { type: 'value' },
        tooltip: { trigger: 'axis' },
        series: [{
          data: sRes.data.map(item => item.count),
          type: 'bar',
          showBackground: true,
          backgroundStyle: { color: 'rgba(180, 180, 180, 0.2)' },
          itemStyle: { color: '#227a63' }
        }]
      })
    },
    roleLabel(role) {
      const map = {
        ADMIN: '管理员',
        EDITOR: '片库维护员',
        PROFESSIONAL: '认证影评人',
        USER: '普通用户'
      }
      return map[role] || '普通用户'
    },
    reportStatusText(status) {
      if (status === 1) return '举报成功'
      if (status === 2) return '已忽略'
      return '待审核'
    },
    reportStatusType(status) {
      if (status === 1) return 'success'
      if (status === 2) return 'info'
      return 'warning'
    },
    normalizeDate(value) {
      if (!value) return ''
      if (Array.isArray(value)) {
        const [year, month, day] = value
        return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`
      }
      return String(value).slice(0, 10)
    },
    formatDate(value) {
      if (!value) return ''
      const normalized = Array.isArray(value)
        ? new Date(value[0], value[1] - 1, value[2], value[3] || 0, value[4] || 0)
        : new Date(value)
      if (Number.isNaN(normalized.getTime())) return ''
      return normalized.toLocaleDateString()
    },
    formatDateTime(value) {
      if (!value) return ''
      const normalized = Array.isArray(value)
        ? new Date(value[0], value[1] - 1, value[2], value[3] || 0, value[4] || 0)
        : new Date(value)
      if (Number.isNaN(normalized.getTime())) return ''
      return normalized.toLocaleString()
    }
  }
}
</script>

<style scoped>
.personal-page {
  min-height: calc(100vh - 52px);
  background: #f3f6f2;
  padding-bottom: 40px;
}

.inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
}

.page-head {
  padding: 24px 20px 8px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.page-head h1 {
  margin: 0 0 6px;
  font-size: 22px;
  color: #1f2f2b;
}

.sub {
  margin: 0;
  font-size: 13px;
  color: #72817c;
}

.home-link {
  color: #227a63;
  font-size: 14px;
  text-decoration: none;
}

.home-link:hover {
  text-decoration: underline;
}

.content {
  margin: 12px auto 0;
  background: #fff;
  border-radius: 8px;
  padding: 24px;
  box-shadow: 0 1px 3px rgba(20, 40, 35, 0.08);
}

.profile-layout {
  display: grid;
  grid-template-columns: 300px 1fr;
  gap: 24px;
}

.profile-card {
  align-self: start;
  padding: 28px;
  border: 1px solid #dfe8e3;
  border-radius: 8px;
  background: linear-gradient(180deg, #f9fbfa 0%, #ffffff 100%);
  text-align: center;
}

.avatar-wrap {
  width: 96px;
  height: 96px;
  margin: 0 auto 16px;
  border-radius: 50%;
  overflow: hidden;
  display: grid;
  place-items: center;
  background: #1f5f4f;
  color: #fff;
  font-size: 38px;
  font-weight: 800;
  box-shadow: 0 12px 32px rgba(31, 95, 79, 0.22);
}

.avatar-wrap img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.profile-card h2 {
  margin: 0;
  font-size: 22px;
  color: #1f2f2b;
}

.username {
  margin: 6px 0 12px;
  color: #7a8884;
  font-size: 13px;
}

.role-tag {
  background: #227a63;
  border-color: #227a63;
}

.signature {
  min-height: 44px;
  margin: 18px 0;
  color: #53635e;
  line-height: 1.6;
}

.profile-meta {
  display: grid;
  gap: 12px;
  margin-top: 18px;
  text-align: left;
}

.profile-meta div,
.stat-card {
  padding: 14px;
  border-radius: 8px;
  border: 1px solid #e1e9e5;
  background: #fff;
}

.profile-meta span,
.stat-card span {
  display: block;
  color: #778681;
  font-size: 12px;
}

.profile-meta strong,
.stat-card strong {
  display: block;
  margin-top: 6px;
  color: #1f2f2b;
  font-size: 16px;
}

.profile-main {
  min-width: 0;
}

.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin-bottom: 20px;
}

.stat-card strong {
  font-size: 24px;
}

.profile-form {
  display: grid;
  gap: 18px;
}

.form-section {
  padding: 20px;
  border: 1px solid #e1e9e5;
  border-radius: 8px;
  background: #fff;
}

.form-section h3 {
  margin: 0 0 18px;
  color: #1f2f2b;
  font-size: 16px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 18px;
}

.form-wide {
  grid-column: 1 / -1;
}

.form-actions {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}

.movie-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(168px, 1fr));
  gap: 20px 16px;
  margin-top: 15px;
}

.empty-tip {
  text-align: center;
  color: #999;
  padding: 40px;
}

.charts-container {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 30px;
  padding: 20px 0;
}

.chart-item {
  background: #fdfdfd;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  padding: 20px;
  transition: all 0.3s;
}

.chart-item:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05);
}

.chart-item h3 {
  margin-top: 0;
  font-size: 16px;
  color: #444;
  text-align: center;
}

.review-item {
  padding: 16px 0;
  border-bottom: 1px solid #eee;
}

.review-item h4 {
  cursor: pointer;
  color: #227a63;
  margin: 0 0 8px;
}

.review-item p {
  color: #56615f;
  line-height: 1.7;
  margin: 0 0 8px;
}

.review-item span {
  font-size: 12px;
  color: #9aa4a0;
}

.reports-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.reports-head h3 {
  margin: 0 0 6px;
  color: #1f2f2b;
  font-size: 16px;
}

.reports-head p {
  margin: 0;
  color: #72817c;
  font-size: 13px;
  line-height: 1.6;
}

.report-table {
  width: 100%;
}

.critic-container {
  max-width: 650px;
  margin: 20px auto;
}

.critic-card {
  border-radius: 8px;
  padding: 30px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.04);
  border: 1px solid transparent;
}

.critic-card h3 {
  font-size: 20px;
  font-weight: 600;
  margin: 0 0 12px;
  color: #222;
  text-align: center;
}

.critic-card p {
  font-size: 14px;
  line-height: 1.6;
  color: #666;
  margin-bottom: 20px;
  text-align: center;
}

.success-card {
  background: #f0faf7;
  border-color: #bcead8;
}

.warning-card {
  background: #fffbeb;
  border-color: #fde68a;
}

.reason-preview {
  margin-top: 15px;
  background: rgba(255, 255, 255, 0.72);
  padding: 15px;
  border-radius: 8px;
  text-align: left;
  border-left: 4px solid #d8964b;
}

.reason-preview p {
  text-align: left;
  margin: 5px 0 0;
}

.default-card {
  background: #fff;
  border-color: #eaeaea;
}

.description {
  text-align: center;
}

.critic-alert {
  padding: 12px 16px;
  border-radius: 8px;
  font-size: 13px;
  margin-bottom: 20px;
  line-height: 1.5;
}

.error-alert {
  background-color: #fef2f2;
  border: 1px solid #fee2e2;
  color: #b91c1c;
}

.submit-btn {
  width: 100%;
  padding: 12px;
  font-weight: bold;
  border-radius: 8px;
}

:deep(.el-input__wrapper),
:deep(.el-textarea__inner) {
  border-radius: 8px;
}

:deep(.el-button--primary) {
  --el-button-bg-color: #227a63;
  --el-button-border-color: #227a63;
  --el-button-hover-bg-color: #1d6855;
  --el-button-hover-border-color: #1d6855;
}

@media (max-width: 900px) {
  .profile-layout,
  .charts-container {
    grid-template-columns: 1fr;
  }

  .stats-row {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 640px) {
  .content {
    padding: 16px;
  }

  .page-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .form-grid,
  .stats-row {
    grid-template-columns: 1fr;
  }

  .form-actions {
    justify-content: stretch;
  }

  .form-actions .el-button {
    flex: 1;
  }

  .reports-head {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>

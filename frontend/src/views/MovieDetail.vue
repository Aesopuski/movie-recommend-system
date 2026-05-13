<template>
  <div class="detail-page">
    <div class="breadcrumb inner">
      <router-link to="/">首页</router-link>
      <span class="sep">›</span>
      <span class="cur">{{ movie?.title || '影片' }}</span>
    </div>

    <div v-if="loading" class="inner loading-wrap">
      <el-skeleton :rows="8" animated />
    </div>

    <template v-else-if="movie">
      <section class="hero inner">
        <div class="poster">
          <img :src="movie.posterUrl || '/placeholder.png'" :alt="movie.title" />
        </div>
        <div class="hero-main">
          <h1 class="title">{{ movie.title }}</h1>
          <p class="meta-line">
            <span v-if="movie.year">{{ movie.year }} 年</span>
            <span v-if="movie.country" class="dot">·</span>
            <span v-if="movie.country">{{ movie.country }}</span>
            <span v-if="movie.duration" class="dot">·</span>
            <span v-if="movie.duration">{{ movie.duration }} 分钟</span>
          </p>
          <div class="score-row">
            <span class="score-num">{{ movie.score ?? '—' }}</span>
            <span class="score-label">综合分</span>
          </div>
          <p v-if="movie.genre" class="genre">{{ movie.genre }}</p>
          <p v-if="movie.director" class="line"><strong>导演</strong> {{ movie.director }}</p>
          <p v-if="movie.actors" class="line"><strong>主演</strong> {{ movie.actors }}</p>
        </div>
      </section>

      <section class="synopsis inner">
        <h2>剧情简介</h2>
        <p class="synopsis-text">{{ movie.description || '暂无简介。' }}</p>
      </section>

      <section class="reviews inner">
        <h2>短评 <span class="count">({{ reviews.length }})</span></h2>

        <div v-if="isLoggedIn" class="composer">
          <el-input
            v-model="newComment"
            type="textarea"
            :rows="3"
            maxlength="800"
            show-word-limit
            placeholder="写下你的观感（登录用户可发表）"
          />
          <div class="composer-row">
            <el-input-number v-model="newRating" :min="1" :max="10" size="small" />
            <span class="hint">评分 1–10（可选）</span>
            <el-button type="primary" :loading="submitting" @click="submitReview">发表短评</el-button>
          </div>
        </div>
        <p v-else class="login-tip">登录后可发表短评。<router-link to="/login">去登录</router-link></p>

        <div v-if="reviews.length === 0" class="empty-reviews">暂无短评，来做第一个吧。</div>
        <ul v-else class="review-list">
          <li v-for="r in reviews" :key="r.id" class="review-item">
            <div class="review-head">
              <span class="who">{{ r.username }}</span>
              <span v-if="r.professional" class="pro-badge" title="专业电影人">电影人</span>
              <span v-if="r.rating != null" class="stars">评分 {{ r.rating }}</span>
              <span class="when">{{ formatTime(r.watchTime) }}</span>
            </div>
            <p class="review-body">{{ r.comment || '（仅评分）' }}</p>
          </li>
        </ul>
      </section>
    </template>

    <div v-else class="inner not-found">
      <p>未找到该影片。</p>
      <router-link to="/">返回首页</router-link>
    </div>
  </div>
</template>

<script>
import { movieAPI } from '../api/api.js'
import { ElMessage } from 'element-plus'

export default {
  name: 'MovieDetail',
  data() {
    return {
      movie: null,
      reviews: [],
      loading: true,
      newComment: '',
      newRating: null,
      submitting: false
    }
  },
  computed: {
    isLoggedIn() {
      return !!localStorage.getItem('token')
    }
  },
  watch: {
    '$route.params.id'() {
      this.loadAll()
    }
  },
  mounted() {
    this.loadAll()
  },
  methods: {
    async loadAll() {
      this.loading = true
      const id = this.$route.params.id
      try {
        const [mRes, rRes] = await Promise.all([
          movieAPI.getMovieById(id),
          movieAPI.getMovieReviews(id)
        ])
        this.movie = mRes.data && mRes.data.id != null ? mRes.data : null
        this.reviews = Array.isArray(rRes.data) ? rRes.data : []
      } catch (e) {
        this.movie = null
        this.reviews = []
        ElMessage.error('加载影片失败')
      } finally {
        this.loading = false
      }
    },
    formatTime(t) {
      if (!t) return ''
      const d = new Date(t)
      if (Number.isNaN(d.getTime())) return t
      return d.toLocaleString('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
    },
    async submitReview() {
      const text = (this.newComment || '').trim()
      if (!text && (this.newRating == null || this.newRating === '')) {
        ElMessage.warning('请填写短评或选择评分')
        return
      }
      this.submitting = true
      try {
        const id = this.$route.params.id
        const res = await movieAPI.postMovieReview(id, {
          comment: text || undefined,
          rating: this.newRating != null ? this.newRating : undefined
        })
        if (res.data.success) {
          ElMessage.success('发表成功')
          this.newComment = ''
          this.newRating = null
          const r = await movieAPI.getMovieReviews(id)
          this.reviews = Array.isArray(r.data) ? r.data : []
        } else {
          ElMessage.error(res.data.message || '发表失败')
        }
      } catch (e) {
        ElMessage.error('发表失败，请确认已登录')
      } finally {
        this.submitting = false
      }
    }
  }
}
</script>

<style scoped>
.detail-page {
  min-height: calc(100vh - 52px);
  padding-bottom: 48px;
  background: #f6f4ef;
}

.inner {
  max-width: 1040px;
  margin: 0 auto;
  padding: 0 20px;
}

.breadcrumb {
  padding: 14px 20px 0;
  font-size: 13px;
  color: #666;
}

.breadcrumb a {
  color: #227a63;
  text-decoration: none;
}

.breadcrumb a:hover {
  text-decoration: underline;
}

.sep {
  margin: 0 6px;
  color: #aaa;
}

.cur {
  color: #333;
}

.loading-wrap {
  padding-top: 32px;
}

.hero {
  display: flex;
  gap: 32px;
  padding: 24px 20px 32px;
  margin-top: 8px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.poster {
  flex-shrink: 0;
  width: 220px;
}

.poster img {
  width: 100%;
  display: block;
  border-radius: 4px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
}

.hero-main {
  flex: 1;
  min-width: 0;
}

.title {
  margin: 0 0 10px;
  font-size: 26px;
  font-weight: 600;
  color: #111;
  letter-spacing: 0.02em;
}

.meta-line {
  margin: 0 0 16px;
  font-size: 13px;
  color: #666;
}

.dot {
  margin: 0 6px;
}

.score-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 12px;
}

.score-num {
  font-size: 28px;
  font-weight: 700;
  color: #e0902d;
}

.score-label {
  font-size: 12px;
  color: #999;
}

.genre {
  margin: 0 0 12px;
  font-size: 13px;
  color: #227a63;
}

.line {
  margin: 6px 0;
  font-size: 14px;
  color: #444;
  line-height: 1.6;
}

.synopsis {
  margin-top: 20px;
  padding: 22px 24px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.synopsis h2 {
  margin: 0 0 12px;
  font-size: 16px;
  color: #111;
  border-left: 4px solid #227a63;
  padding-left: 10px;
}

.synopsis-text {
  margin: 0;
  font-size: 14px;
  line-height: 1.85;
  color: #444;
}

.reviews {
  margin-top: 20px;
  padding: 22px 24px 28px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.reviews h2 {
  margin: 0 0 16px;
  font-size: 16px;
  color: #111;
  border-left: 4px solid #227a63;
  padding-left: 10px;
}

.count {
  font-weight: 400;
  color: #888;
  font-size: 14px;
}

.composer {
  margin-bottom: 20px;
}

.composer-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
  flex-wrap: wrap;
}

.hint {
  font-size: 12px;
  color: #888;
}

.login-tip {
  font-size: 13px;
  color: #666;
  margin-bottom: 16px;
}

.login-tip a {
  color: #227a63;
}

.empty-reviews {
  font-size: 14px;
  color: #888;
}

.review-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.review-item {
  padding: 16px 0;
  border-bottom: 1px solid #eee;
}

.review-item:last-child {
  border-bottom: none;
}

.review-head {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  font-size: 13px;
  margin-bottom: 8px;
}

.who {
  font-weight: 600;
  color: #227a63;
}

.pro-badge {
  display: inline-block;
  padding: 0 6px;
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
  color: #7a4b00;
  background: linear-gradient(135deg, #fff4d6, #ffe6a8);
  border: 1px solid #e8c97a;
  border-radius: 3px;
}

.stars {
  color: #e0902d;
}

.when {
  margin-left: auto;
  color: #aaa;
  font-size: 12px;
}

.review-body {
  margin: 0;
  font-size: 14px;
  line-height: 1.75;
  color: #333;
}

.not-found {
  padding: 48px 20px;
  text-align: center;
  color: #666;
}

.not-found a {
  color: #227a63;
}
</style>

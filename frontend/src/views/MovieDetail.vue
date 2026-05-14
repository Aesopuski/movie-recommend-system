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

      <section class="review-section inner">
        <h2>影片评价 <span class="count">({{ reviews.length }})</span></h2>

        <div v-if="isLoggedIn" class="post-review-box">
          <div class="rate-box">
            <span>为影片打分：</span>
            <el-rate v-model="newRating" :max="10" show-score allow-half></el-rate>
          </div>
          <el-input v-model="newComment" type="textarea" :rows="3" placeholder="写下你的观影感受..."></el-input>
          <div class="post-btn-wrap">
            <el-button type="primary" :loading="submitting" @click="submitReview(null, null)">发布长评</el-button>
          </div>
        </div>
        <p v-else class="login-tip">登录后可发表评论。<router-link to="/login">去登录</router-link></p>

        <div v-if="reviews.length === 0" class="empty-reviews">暂无评论，来做第一个吧。</div>

        <div v-else class="review-list">
          <div v-for="review in reviews" :key="review.id" class="review-item">

            <div class="review-main">
              <div class="user-info">
                <span class="username">{{ review.username }}</span>
                <el-tag v-if="review.professional" type="warning" size="small" effect="dark" class="pro-tag">认证影评人</el-tag>
                <span class="time">{{ formatTime(review.watchTime) }}</span>
                <el-rate v-if="review.rating" :model-value="review.rating" disabled show-score :max="10" class="mini-rate"></el-rate>
              </div>
              <div class="content">{{ review.comment }}</div>
              <div class="actions">
                <span class="reply-btn" @click="openReplyBox(review.id, review.username)">回复</span>
              </div>
            </div>

            <div class="reply-list" v-if="review.replies && review.replies.length > 0">
              <div v-for="reply in review.replies" :key="reply.id" class="reply-item">
                <div class="user-info">
                  <span class="username">{{ reply.username }}</span>
                  <el-tag v-if="reply.professional" type="warning" size="small" effect="dark" class="pro-tag">认证影评人</el-tag>
                  <span v-if="reply.replyToUsername" class="reply-to"> 回复 @{{ reply.replyToUsername }}：</span>
                  <span v-else class="reply-to">：</span>
                </div>
                <div class="content">{{ reply.comment }}</div>
                <div class="actions">
                  <span class="time">{{ formatTime(reply.watchTime) }}</span>
                  <span class="reply-btn" @click="openReplyBox(review.id, reply.username)">回复</span>
                </div>
              </div>
            </div>

            <div v-if="activeReplyBox === review.id" class="sub-reply-box">
              <el-input v-model="replyText" :placeholder="`回复 @${replyTargetUser} :`" size="small"></el-input>
              <div class="sub-reply-actions">
                <el-button type="primary" size="small" :loading="submitting" @click="submitReview(review.id, replyTargetUser)">发送</el-button>
                <el-button size="small" @click="activeReplyBox = null">取消</el-button>
              </div>
            </div>

          </div>
        </div>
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

      // --- 主评论相关的绑定的数据 (保留了你原来的) ---
      newComment: '',
      newRating: null,
      submitting: false,

      // --- 💡 新增：楼中楼回复相关的绑定数据 ---
      activeReplyBox: null, // 当前打开了哪个主评论的回复框 (存放 parentId)
      replyTargetUser: '',  // 当前正在回复谁
      replyText: ''         // 子回复框里输入的文字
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
    // 保留了你优秀的并发加载逻辑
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

    // 时间格式化
    formatTime(t) {
      if (!t) return ''
      const d = new Date(t)
      if (Number.isNaN(d.getTime())) return t
      return d.toLocaleString('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
    },

    // 💡 新增：打开盖楼的输入框
    openReplyBox(parentId, targetUsername) {
      if (!this.isLoggedIn) {
        ElMessage.warning('请先登录后再回复哦')
        return
      }
      this.activeReplyBox = parentId
      this.replyTargetUser = targetUsername
      this.replyText = ''
    },

    // 💡 升级版提交方法：既能发主评论，也能发楼中楼回复
    async submitReview(parentId = null, replyToUsername = null) {
      // 判断当前是发回复还是发主评论
      const isReply = parentId != null
      const text = isReply ? (this.replyText || '').trim() : (this.newComment || '').trim()
      const rating = isReply ? null : this.newRating // 回复不需要打分

      if (!text && (rating == null || rating === '')) {
        ElMessage.warning(isReply ? '请填写回复内容' : '请填写短评或选择评分')
        return
      }

      this.submitting = true
      try {
        const id = this.$route.params.id
        // 带着父ID和回复目标一起发给你的 Java 后端
        const res = await movieAPI.postMovieReview(id, {
          comment: text || undefined,
          rating: rating != null ? rating : undefined,
          parentId: parentId,
          replyToUsername: replyToUsername
        })

        if (res.data.success) {
          ElMessage.success(isReply ? '回复成功' : '发表成功')

          // 清空对应的输入框
          if (isReply) {
            this.activeReplyBox = null
            this.replyText = ''
          } else {
            this.newComment = ''
            this.newRating = null
          }

          // 重新拉取最新的评论列表（带有最新鲜的楼中楼数据！）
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
/* 1. 页面整体与顶部布局 (保留原样) */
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
.sep { margin: 0 6px; color: #aaa; }
.cur { color: #333; }
.loading-wrap { padding-top: 32px; }

/* 2. 电影信息海报区 (保留原样) */
.hero {
  display: flex;
  gap: 32px;
  padding: 24px 20px 32px;
  margin-top: 8px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}
.poster { flex-shrink: 0; width: 220px; }
.poster img {
  width: 100%; display: block; border-radius: 4px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
}
.hero-main { flex: 1; min-width: 0; }
.title { margin: 0 0 10px; font-size: 26px; font-weight: 600; color: #111; letter-spacing: 0.02em; }
.meta-line { margin: 0 0 16px; font-size: 13px; color: #666; }
.dot { margin: 0 6px; }
.score-row { display: flex; align-items: baseline; gap: 8px; margin-bottom: 12px; }
.score-num { font-size: 28px; font-weight: 700; color: #e0902d; }
.score-label { font-size: 12px; color: #999; }
.genre { margin: 0 0 12px; font-size: 13px; color: #227a63; }
.line { margin: 6px 0; font-size: 14px; color: #444; line-height: 1.6; }

/* 3. 剧情简介 (保留原样) */
.synopsis {
  margin-top: 20px;
  padding: 22px 24px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}
.synopsis h2 {
  margin: 0 0 12px; font-size: 16px; color: #111;
  border-left: 4px solid #227a63; padding-left: 10px;
}
.synopsis-text { margin: 0; font-size: 14px; line-height: 1.85; color: #444; }

/* =======================================================
   4. 💡 完美融合的新版评论区 (继承你原有的优秀配色和边距)
======================================================== */
.review-section {
  margin-top: 20px;
  padding: 22px 24px 28px;
  background: #fff;
  border-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}
.review-section h2 {
  margin: 0 0 16px; font-size: 16px; color: #111;
  border-left: 4px solid #227a63; padding-left: 10px;
}
.count { font-weight: 400; color: #888; font-size: 14px; }

/* 发评论输入框 */
.post-review-box {
  margin-bottom: 20px;
  padding-bottom: 20px;
  border-bottom: 1px solid #eee;
}
.rate-box {
  display: flex; align-items: center; margin-bottom: 12px;
  font-size: 14px; color: #444; font-weight: bold;
}
.post-btn-wrap { margin-top: 12px; text-align: right; }

/* 提示与空状态 */
.login-tip { font-size: 13px; color: #666; margin-bottom: 16px; }
.login-tip a { color: #227a63; text-decoration: none; }
.empty-reviews { font-size: 14px; color: #888; text-align: center; padding: 20px 0; }

/* 评论列表 */
.review-item { padding: 20px 0; border-bottom: 1px solid #eee; }
.review-item:last-child { border-bottom: none; padding-bottom: 0; }
.user-info { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }

/* 完美还原你原来的用户名和时间样式 */
.username { font-weight: 600; color: #227a63; font-size: 14px; }
.time { color: #aaa; font-size: 12px; margin-left: auto; }
.content { font-size: 14px; line-height: 1.75; color: #333; margin-bottom: 10px; }

/* 交互按钮 */
.actions { font-size: 13px; color: #999; display: flex; justify-content: flex-end; }
.reply-btn { cursor: pointer; transition: color 0.2s; }
.reply-btn:hover { color: #227a63; text-decoration: underline; }

/* 楼中楼特有样式 */
.reply-list {
  background: #f9f9f9;
  padding: 16px 20px;
  border-radius: 4px;
  margin-top: 15px;
}
.reply-item { margin-bottom: 16px; }
.reply-item:last-child { margin-bottom: 0; }
.reply-to { color: #666; font-size: 13px; }

/* 修复楼中楼的时间对齐 */
.reply-item .user-info { margin-bottom: 4px; }
.reply-item .time { margin-left: 0; }
.reply-item .actions { justify-content: flex-start; gap: 15px; margin-top: 6px; }

/* 楼中楼输入框 */
.sub-reply-box {
  margin-top: 15px;
  background: #f9f9f9;
  padding: 15px;
  border-radius: 4px;
  display: flex;
  gap: 10px;
  align-items: flex-start;
}
.sub-reply-actions { display: flex; gap: 8px; flex-shrink: 0; }

/* 5. 其他杂项 */
.not-found { padding: 48px 20px; text-align: center; color: #666; }
.not-found a { color: #227a63; }

/* 💡 绝杀：重写 Element Plus 的标签，还原你原本那个绝美的渐变金色金牌标识！ */
:deep(.pro-tag) {
  border: 1px solid #e8c97a;
  color: #7a4b00;
  background: linear-gradient(135deg, #fff4d6, #ffe6a8);
  border-radius: 3px;
  font-weight: 600;
  padding: 0 6px;
  height: 20px;
  line-height: 18px;
}
/* 把默认的蓝色按钮改成你的主色调 */
:deep(.el-button--primary) {
  background-color: #227a63;
  border-color: #227a63;
}
:deep(.el-button--primary:hover) {
  background-color: #1e6b56;
  border-color: #1e6b56;
}
</style>

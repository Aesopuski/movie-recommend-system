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
          <div v-if="movie.genre" class="genre-tags">
            <el-tag
                v-for="g in movie.genre.split(',')"
                :key="g"
                class="clickable-tag"
                effect="plain"
                @click="$router.push({ name: 'Category', params: { genre: g.trim() } })"
            >
              {{ g.trim() }}
            </el-tag>
          </div>
          <p v-if="movie.director" class="line">
            <strong>导演</strong>
            <span class="clickable-text" @click="$router.push({ name: 'Director', params: { name: movie.director } })">
    {{ movie.director }}
  </span>
          </p>
          <p v-if="movie.actors" class="line">
            <strong>主演</strong>
            <span
                v-for="(actor, index) in movie.actors.split(',')"
                :key="index"
                class="clickable-text"
                @click="$router.push({ name: 'Actor', params: { name: actor.trim() } })"
            >
    {{ actor.trim() }}{{ index < movie.actors.split(',').length - 1 ? ' / ' : '' }}
  </span>
          </p>
          <div class="action-buttons" style="margin-top: 25px; display: flex; gap: 15px;">
            <el-button
                :type="isFavorite ? 'warning' : 'default'"
                :plain="!isFavorite"
                @click="toggleFavorite">
              ⭐ {{ isFavorite ? '已收藏' : '加入收藏' }}
            </el-button>

            <el-button
                :type="isWatched ? 'success' : 'default'"
                :plain="!isWatched"
                @click="toggleWatched">
              ✅ {{ isWatched ? '我看过' : '标记看过' }}
            </el-button>

            <el-button
                :type="isDisliked ? 'danger' : 'default'"
                :plain="!isDisliked"
                @click="toggleDislike">
              👎 {{ isDisliked ? '已拉黑' : '不喜欢' }}
            </el-button>
          </div>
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
                <span class="time">{{ formatTime(review.watchTime) }}</span>
                <span class="action-item" :class="{ active: review.userLikeType === 1 }" @click="handleLikeDislike(review, 1)">
                  👍 {{ review.likeCount || 0 }}
                </span>
                <span class="action-item" :class="{ active: review.userLikeType === 2 }" @click="handleLikeDislike(review, 2)">
                  👎 {{ review.dislikeCount || 0 }}
                </span>
                <span class="reply-btn" @click="openReplyBox(review.id, review.username)">回复</span>
                <span class="report-btn"
                      v-if="isLoggedIn && (currentRole === 'PROFESSIONAL' || currentRole === 'ADMIN') && review.username !== currentUsername"
                      @click="openReportDialog(review.id)">
                  🚩 举报
                </span>
                <span class="reply-btn" style="color:#F56C6C; margin-left: 15px;"
                      v-if="review.username === currentUsername || currentRole === 'ADMIN'"
                      @click="handleDeleteReview(review.id)">删除</span>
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
                  <span class="action-item" :class="{ active: reply.userLikeType === 1 }" @click="handleLikeDislike(reply, 1)">
                    👍 {{ reply.likeCount || 0 }}
                  </span>
                  <span class="action-item" :class="{ active: reply.userLikeType === 2 }" @click="handleLikeDislike(reply, 2)">
                    👎 {{ reply.dislikeCount || 0 }}
                  </span>
                  <span class="reply-btn" @click="openReplyBox(review.id, reply.username)">回复</span>
                  <span class="report-btn"
                        v-if="isLoggedIn && (currentRole === 'PROFESSIONAL' || currentRole === 'ADMIN') && reply.username !== currentUsername"
                        @click="openReportDialog(reply.id)">
                    🚩 举报
                  </span>
                  <span class="reply-btn" style="color:#F56C6C; margin-left: 15px;"
                        v-if="reply.username === currentUsername || currentRole === 'ADMIN'"
                        @click="handleDeleteReview(reply.id)">删除</span>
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
    <!-- 💡 新增：举报评论弹窗 -->
    <el-dialog v-model="reportDialogVisible" title="举报违规评论" width="450px" class="report-dialog">
      <el-form label-position="top">
        <el-form-item label="请选择或填写举报原因（必填）">
          <el-radio-group v-model="reportReasonOption" class="report-radio-group">
            <el-radio label="低俗色情">🔞 低俗色情内容</el-radio>
            <el-radio label="恶意谩骂">🤬 恶意粗口谩骂或人身攻击</el-radio>
            <el-radio label="广告骚扰">📢 垃圾广告、推广及欺诈</el-radio>
            <el-radio label="剧透内容">🍿 无预警恶意剧透影响观影</el-radio>
            <el-radio label="other">✍️ 其他原因（下方手动输入）</el-radio>
          </el-radio-group>
          <div style="margin-top: 12px; width: 100%;" v-if="reportReasonOption === 'other'">
            <el-input
              type="textarea"
              :rows="3"
              placeholder="请详细描述具体的举报原因（至少2个字）..."
              v-model="customReportReason"
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reportDialogVisible = false">取消</el-button>
        <el-button type="danger" @click="submitReport">确认提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { movieAPI, userAPI } from '../api/api.js'
import { ElMessage } from 'element-plus'

export default {
  name: 'MovieDetail',
  data() {
    return {
      movie: null,
      reviews: [],
      loading: true,

      // 💡 新增：这三个状态必须在 data 里声明，按钮才能随之变色！
      isFavorite: false,
      isWatched: false,
      isDisliked: false,

      newComment: '',
      newRating: null,
      submitting: false,

      activeReplyBox: null,
      replyTargetUser: '',
      replyText: '',

      currentUsername: localStorage.getItem('username') || '',
      currentRole: localStorage.getItem('role') || '',

      // 💡 评论举报弹窗相关状态
      reportDialogVisible: false,
      reportingReviewId: null,
      reportReasonOption: '恶意谩骂',
      customReportReason: ''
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

    openReplyBox(parentId, targetUsername) {
      if (!this.isLoggedIn) {
        ElMessage.warning('请先登录后再回复哦')
        return
      }
      this.activeReplyBox = parentId
      this.replyTargetUser = targetUsername
      this.replyText = ''
    },

    async submitReview(parentId = null, replyToUsername = null) {
      const isReply = parentId != null
      const text = isReply ? (this.replyText || '').trim() : (this.newComment || '').trim()
      const rating = isReply ? null : this.newRating

      if (!text && (rating == null || rating === '')) {
        ElMessage.warning(isReply ? '请填写回复内容' : '请填写短评或选择评分')
        return
      }

      this.submitting = true
      try {
        const id = this.$route.params.id
        const res = await movieAPI.postMovieReview(id, {
          comment: text || undefined,
          rating: rating != null ? rating : undefined,
          parentId: parentId,
          replyToUsername: replyToUsername
        })

        if (res.data.success) {
          ElMessage.success(isReply ? '回复成功' : '发表成功')
          if (isReply) {
            this.activeReplyBox = null
            this.replyText = ''
          } else {
            this.newComment = ''
            this.newRating = null
          }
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
    },

    async handleDeleteReview(reviewId) {
      if (!confirm('确定要删除这条评论吗？删除后无法恢复！')) return;
      try {
        const res = await movieAPI.deleteMovieReview(reviewId);
        if (res.data.success) {
          this.$message.success('删除成功');
          this.loadAll();
        } else {
          this.$message.error(res.data.message || '删除失败');
        }
      } catch (e) {
        this.$message.error('删除请求失败');
      }
    },

    // ==========================================
    // 💡 核心修复区：只保留下面这三个完美的翻转方法
    // ==========================================
    async toggleFavorite() {
      if (!this.isLoggedIn) { this.$message.warning('请先登录哦'); return; }
      const res = await userAPI.toggleFavorite(this.movie.id);
      if (res.data.success) {
        this.isFavorite = res.data.status; // 接收后端的亮暗状态
        this.$message.success(res.data.message);
      }
    },

    async toggleWatched() {
      if (!this.isLoggedIn) { this.$message.warning('请先登录哦'); return; }
      const res = await userAPI.toggleHistory(this.movie.id);
      if (res.data.success) {
        this.isWatched = res.data.status; // 接收后端的亮暗状态
        this.$message.success(res.data.message);
      }
    },

    async toggleDislike() {
      if (!this.isLoggedIn) { this.$message.warning('请先登录哦'); return; }
      const res = await userAPI.toggleDislike(this.movie.id);
      if (res.data.success) {
        this.isDisliked = res.data.status; // 接收后端的亮暗状态
        this.$message.success(res.data.message);
      }
    },

    // 💡 处理评论/回复的点赞与点踩
    async handleLikeDislike(reviewItem, type) {
      if (!this.isLoggedIn) {
        ElMessage.warning('请先登录后再操作哦');
        return;
      }
      try {
        const res = await movieAPI.toggleLikeDislike(reviewItem.id, type);
        if (res.data.success) {
          // 💡 局部刷新列表项数据，无需重载全页，交互极致流畅！
          reviewItem.userLikeType = res.data.userLikeType;
          reviewItem.likeCount = res.data.likeCount;
          reviewItem.dislikeCount = res.data.dislikeCount;
          ElMessage.success(res.data.message);
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        console.error(e);
        ElMessage.error('操作失败');
      }
    },

    // 💡 影评人：打开举报弹窗
    openReportDialog(reviewId) {
      this.reportingReviewId = reviewId;
      this.reportReasonOption = '恶意谩骂';
      this.customReportReason = '';
      this.reportDialogVisible = true;
    },

    // 💡 影评人：提交举报信息到后台进行审核
    async submitReport() {
      let reason = this.reportReasonOption;
      if (reason === 'other') {
        reason = this.customReportReason.trim();
      } else {
        if (reason === '低俗色情') reason = '🔞 低俗色情内容';
        if (reason === '恶意谩骂') reason = '🤬 恶意粗口谩骂或人身攻击';
        if (reason === '广告骚扰') reason = '📢 垃圾广告、推广及欺诈';
        if (reason === '剧透内容') reason = '🍿 无预警恶意剧透影响观影';
      }
      if (!reason || reason.length < 2) {
        ElMessage.warning('请填写有效的举报原因（至少2个字）');
        return;
      }
      try {
        const res = await movieAPI.reportComment(this.reportingReviewId, reason);
        if (res.data.success) {
          ElMessage.success(`${res.data.message}，可在个人中心“我的举报”查看处理状态`);
          this.reportDialogVisible = false;
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        console.error(e);
        ElMessage.error('举报提交失败');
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
.clickable-tag { cursor: pointer;
  margin-right: 8px;
  margin-bottom: 12px;
}
.clickable-tag:hover {
  background-color: #227a63;
  color: white;
}
.clickable-text {
  color: #227a63;
  cursor: pointer;
  transition: all 0.2s;
}
.clickable-text:hover {
  text-decoration: underline;
  color: #1e6b56;
}

/* 💡 新增点赞点踩与举报交互美化样式 */
.actions {
  display: flex;
  gap: 16px;
  align-items: center;
  margin-top: 6px;
}
.action-item {
  cursor: pointer;
  user-select: none;
  font-size: 13px;
  color: #888;
  transition: all 0.2s ease;
  display: flex;
  align-items: center;
  gap: 4px;
}
.action-item:hover {
  color: #227a63;
  transform: scale(1.05);
}
.action-item.active {
  color: #227a63;
  font-weight: bold;
}
.report-btn {
  cursor: pointer;
  font-size: 13px;
  color: #e6a23c;
  transition: color 0.2s;
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: 15px;
}
.report-btn:hover {
  color: #f56c6c;
  text-decoration: underline;
}
.report-radio-group {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: flex-start;
  margin-top: 10px;
}
</style>

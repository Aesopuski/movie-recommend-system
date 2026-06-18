import axios from 'axios'
import { ElMessage } from 'element-plus'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000
})

// 添加响应拦截器处理 401/403 登录过期
api.interceptors.response.use(
  response => response,
  error => {
    if (error.response && (error.response.status === 401 || error.response.status === 403)) {
      // 如果后端返回 401 或 403 (无权限或未授权状态)
      localStorage.removeItem('token')
      localStorage.removeItem('username')
      localStorage.removeItem('role')
      ElMessage.error('登录已过期，请重新登录！')
      window.location.href = '/login'
    }
    return Promise.reject(error)
  }
)

api.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

export const statsAPI = {
    // 个人画像接口
    getPersonalGenre: () => api.get('/stats/personal/genre'),
    getPersonalScore: () => api.get('/stats/personal/score'),

    // 管理员大盘接口
    getGlobalGenre: () => api.get('/stats/global/genre'),
    getGlobalScore: () => api.get('/stats/global/score'),

    // 系统监控接口
    getSystemStats: () => api.get('/stats/system')
}
// 给收藏和历史记录发请求的接口
export const userAPI = {
    toggleFavorite: (movieId) => api.post(`/user/favorite/${movieId}`),
    toggleHistory: (movieId) => api.post(`/user/history/${movieId}`),
    toggleDislike: (movieId) => api.post(`/user/dislike/${movieId}`),
    getFavorites: () => api.get('/user/favorites'),
    getHistory: () => api.get('/user/history'),
    getMyReviews: () => api.get('/user/reviews'), // 💡 新增
    getProfile: () => api.get('/user/profile'),
    updateProfile: (data) => api.put('/user/profile', data),
    getBlacklist: () => api.get('/user/blacklist'),

    // 💡 影评人认证 API
    applyCritic: (data) => api.post('/user/apply-critic', data),
    getCriticStatus: () => api.get('/user/critic-status'),
    getCriticApplications: () => api.get('/user/admin/critic-applications'),
    reviewCriticApplication: (userId, data) => api.post(`/user/admin/critic-applications/${userId}/review`, data),
    getUserReviewsForAdmin: (userId) => api.get(`/user/admin/users/${userId}/reviews`)
}
export const authAPI = {
  register: (data) => api.post('/auth/register', data),
  login: (data) => api.post('/auth/login', data),
  getUser: () => api.get('/auth/user')
}

export const movieAPI = {
  getHotMovies: (limit = 10) => api.get(`/movies/hot?limit=${limit}`),
  getRecommendedMovies: (limit = 10) => api.get(`/movies/recommended?limit=${limit}`),
  getNewMovies: (limit = 10) => api.get(`/movies/new?limit=${limit}`),
  getSmartRecommend: (params) => api.get('/movies/smart-recommend', { params }),
  searchMovies: (keyword, limit = 20) => api.get(`/movies/search?keyword=${encodeURIComponent(keyword)}&limit=${limit}`),
  getMoviePage: (params) => api.get('/movies/page', { params }),
  getMovieById: (id) => api.get(`/movies/${id}`),
  getMovieReviews: (id) => api.get(`/movies/${id}/reviews`),
  postMovieReview: (id, data) => api.post(`/movies/${id}/reviews`, data),
  deleteMovieReview: (reviewId) => api.delete(`/movies/reviews/${reviewId}`),
  addMovie: (data) => api.post('/movies', data),
  updateMovie: (data) => api.put(`/movies/${data.id}`, data),
  deleteMovie: (id) => api.delete(`/movies/${id}`),
  syncVectorStore: () => api.post('/movies/vector/sync'),
  syncMovieVector: (id) => api.post(`/movies/${id}/vector/sync`),
  getMoviesByGenre: (genre) => api.get(`/movies/category?genre=${encodeURIComponent(genre)}`),
  getMoviesByDirector: (name) => api.get(`/movies/search/director?name=${encodeURIComponent(name)}`),
  getMoviesByActor: (name) => api.get(`/movies/search/actor?name=${encodeURIComponent(name)}`),

  // 💡 点赞/点踩与举报 API
  toggleLikeDislike: (reviewId, type) => api.post(`/movies/reviews/${reviewId}/like-dislike`, { type }),
  reportComment: (reviewId, reason) => api.post(`/movies/reviews/${reviewId}/report`, { reason }),
  getMyReports: () => api.get('/movies/reports/my'),
  getReports: () => api.get('/movies/admin/reports'),
  handleReport: (reportId, action) => api.post(`/movies/admin/reports/${reportId}/handle`, { action })
}

export const chatAPI = {
    streamChat: (message, sessionId) => {
        const token = localStorage.getItem('token')
        const params = new URLSearchParams({ message, sessionId })
        if (token) params.append('token', token)
        return new EventSource(`/api/chat/stream?${params.toString()}`)
    },

    getHistory: () => api.get('/chat/history'),
    saveChat: (data) => api.post('/chat/save', data)
}

export const strategyAPI = {
  getAllStrategies: () => api.get('/strategy'),
  getActiveStrategy: () => api.get('/strategy/active'),
  getStrategyById: (id) => api.get(`/strategy/${id}`),
  addStrategy: (data) => api.post('/strategy', data),
  updateStrategy: (data) => api.put(`/strategy/${data.id}`, data),
  deleteStrategy: (id) => api.delete(`/strategy/${id}`),
  activateStrategy: (id) => api.put(`/strategy/${id}/activate`),
  deactivateStrategy: (id) => api.put(`/strategy/${id}/deactivate`),
  toggleStrategy: (id) => api.put(`/strategy/${id}/toggle`)
}

export default api

import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000
})

api.interceptors.request.use(config => {
    // 添加响应拦截器处理 401 登录过期
    api.interceptors.response.use(
        response => response,
        error => {
            if (error.response && error.response.status === 403) {
                // 如果后端返回 403(无权限) 或类似未授权状态
                localStorage.removeItem('token')
                localStorage.removeItem('username')
                localStorage.removeItem('role')
                alert('登录已过期，请重新登录！')
                window.location.href = '/login'
            }
            return Promise.reject(error)
        }
    )
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})
// 在你的 api.js 中加入
export const statsAPI = {
    getGenreStats: () => axios.get('/api/stats/genre'),
    getScoreStats: () => axios.get('/api/stats/score')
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
  addMovie: (data) => api.post('/movies', data),
  updateMovie: (data) => api.put(`/movies/${data.id}`, data),
  deleteMovie: (id) => api.delete(`/movies/${id}`)
}

export const chatAPI = {
  streamChat: (message, sessionId) => {
    const token = localStorage.getItem('token')
    const params = new URLSearchParams({ message, sessionId })
    if (token) params.append('token', token)
    return new EventSource(`/api/chat/stream?${params.toString()}`)
  }
}

export const strategyAPI = {
  getAllStrategies: () => api.get('/strategy'),
  getActiveStrategy: () => api.get('/strategy/active'),
  getStrategyById: (id) => api.get(`/strategy/${id}`),
  addStrategy: (data) => api.post('/strategy', data),
  updateStrategy: (data) => api.put(`/strategy/${data.id}`, data),
  deleteStrategy: (id) => api.delete(`/strategy/${id}`),
  activateStrategy: (id) => api.put(`/strategy/${id}/activate`)
}

export default api
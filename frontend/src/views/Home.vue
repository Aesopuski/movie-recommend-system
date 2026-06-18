<template>
  <div class="home">
    <div class="sub-nav inner">
      <div class="search-row">
        <el-input
          v-model="searchQuery"
          clearable
          placeholder="搜索片名、导演…"
          class="search-input"
          @keyup.enter="searchMovies"
          @clear="clearSearch"
        />
        <el-button type="primary" class="search-btn" @click="searchMovies">搜索</el-button>
      </div>
    </div>

    <div class="tabs inner">
      <button type="button" :class="{ on: activeTab === 'hot' }" @click="switchTab('hot')">全部电影</button>
      <button type="button" :class="{ on: activeTab === 'recommended' }" @click="switchTab('recommended')">高分精选</button>
      <button type="button" :class="{ on: activeTab === 'smart' }" @click="onSmartTab">智能推荐</button>
      <button type="button" :class="{ on: activeTab === 'new' }" @click="switchTab('new')">新片</button>
    </div>

    <div v-if="activeTab === 'smart'" class="smart-bar inner">
      <el-input
        v-model="smartKeyword"
        clearable
        placeholder="用自然语言描述偏好，如：烧脑 反转 科幻"
        @keyup.enter="loadSmartRecommend"
      />
      <el-select v-model="smartGenre" placeholder="类型" clearable style="width: 140px">
        <el-option label="全部" value="" />
        <el-option label="科幻" value="科幻" />
        <el-option label="剧情" value="剧情" />
        <el-option label="悬疑" value="悬疑" />
        <el-option label="动作" value="动作" />
        <el-option label="爱情" value="爱情" />
      </el-select>
      <el-button type="success" @click="loadSmartRecommend">生成</el-button>
    </div>

    <div class="grid-wrap inner">
      <p v-if="listEmpty" class="empty">暂无影片数据，请确认数据库已导入 <code>schema.sql</code> 并启动后端。</p>
      <div v-else class="movie-grid">
        <MovieCard
          v-for="movie in displayMovies"
          :key="movie.id"
          :movie="movie"
          @open="openDetail"
        />
      </div>
    </div>
  </div>
</template>

<script>
import { movieAPI } from '../api/api.js'
import MovieCard from '../components/MovieCard.vue'
import { ElMessage } from 'element-plus'

export default {
  name: 'Home',
  components: { MovieCard },
  data() {
    return {
      hotMovies: [],
      recommendedMovies: [],
      newMovies: [],
      smartMovies: [],
      smartKeyword: '',
      smartGenre: '',
      activeTab: 'hot',
      searchQuery: '',
      searchResults: []
    }
  },
  computed: {
    displayMovies() {
      const q = (this.searchQuery || '').trim()
      if (q) {
        return this.searchResults
      }
      switch (this.activeTab) {
        case 'hot':
          return this.hotMovies
        case 'recommended':
          return this.recommendedMovies
        case 'smart':
          return this.smartMovies.length ? this.smartMovies : this.recommendedMovies
        case 'new':
          return this.newMovies
        default:
          return this.hotMovies
      }
    },
    listEmpty() {
      return !this.displayMovies || this.displayMovies.length === 0
    }
  },
  mounted() {
    this.fetchMovies()
  },
  methods: {
    switchTab(tab) {
      this.searchQuery = ''
      this.searchResults = []
      this.activeTab = tab
    },
    clearSearch() {
      this.searchResults = []
    },
    async fetchMovies() {
      try {
        const [hotRes, recRes, newRes] = await Promise.all([
          movieAPI.getHotMovies(120),
          movieAPI.getRecommendedMovies(120),
          movieAPI.getNewMovies(120)
        ])
        this.hotMovies = Array.isArray(hotRes.data) ? hotRes.data : []
        this.recommendedMovies = Array.isArray(recRes.data) ? recRes.data : []
        this.newMovies = Array.isArray(newRes.data) ? newRes.data : []
        await this.loadSmartRecommend()
      } catch (error) {
        console.error('获取电影失败:', error)
        ElMessage.error('无法加载影片列表，请检查后端与代理是否可用')
      }
    },
    onSmartTab() {
      this.searchQuery = ''
      this.searchResults = []
      this.activeTab = 'smart'
      this.loadSmartRecommend()
    },
    async loadSmartRecommend() {
      try {
        const res = await movieAPI.getSmartRecommend({
          keyword: this.smartKeyword || undefined,
          genre: this.smartGenre || undefined,
          limit: 24
        })
        this.smartMovies = Array.isArray(res.data) ? res.data : []
      } catch (e) {
        console.error('智能推荐加载失败', e)
      }
    },
    async searchMovies() {
      const q = (this.searchQuery || '').trim()
      if (!q) {
        this.searchResults = []
        return
      }
      try {
        const res = await movieAPI.searchMovies(q, 48)
        this.searchResults = Array.isArray(res.data) ? res.data : []
        if (this.searchResults.length === 0) {
          ElMessage.info(`未找到与“${q}”匹配的影片`)
        }
      } catch (error) {
        console.error('搜索失败:', error)
        ElMessage.error('搜索失败')
      }
    },
    openDetail(movie) {
      if (movie && movie.id != null) {
        this.$router.push({ name: 'MovieDetail', params: { id: String(movie.id) } })
      }
    }
  }
}
</script>

<style scoped>
.home {
  min-height: calc(100vh - 52px);
  padding-bottom: 40px;
}

.inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
}

.sub-nav {
  padding: 20px 20px 12px;
}

.search-row {
  display: flex;
  gap: 12px;
  max-width: 640px;
}

.search-input {
  flex: 1;
}

.search-btn {
  flex-shrink: 0;
}

.tabs {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
  padding: 0 20px 12px;
  border-bottom: 1px solid #e0dcd4;
}

.tabs button {
  border: none;
  background: transparent;
  padding: 10px 18px;
  font-size: 15px;
  color: #555;
  cursor: pointer;
  border-radius: 4px 4px 0 0;
}

.tabs button.on {
  color: #227a63;
  font-weight: 600;
  background: #fff;
  box-shadow: 0 -1px 0 #fff;
  margin-bottom: -1px;
  border: 1px solid #e0dcd4;
  border-bottom-color: #fff;
}

.smart-bar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  padding: 12px 20px 20px;
}

.grid-wrap {
  padding-top: 8px;
}

.movie-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(168px, 1fr));
  gap: 20px 16px;
}

.empty {
  text-align: center;
  padding: 48px 16px;
  color: #888;
  font-size: 14px;
  line-height: 1.8;
}

.empty code {
  font-size: 13px;
  background: #eee;
  padding: 2px 6px;
  border-radius: 4px;
}
</style>

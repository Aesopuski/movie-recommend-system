<template>
  <div class="personal-page">
    <div class="page-head inner">
      <h1>个人中心</h1>
      <p class="sub">管理偏好与收藏（布局与全站一致）</p>
    </div>
    <div class="content inner">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="观影历史" name="history">
          <div class="history-list">
            <p class="empty-tip">暂无观影历史</p>
          </div>
        </el-tab-pane>
        <el-tab-pane label="我的收藏" name="favorites">
          <div class="movie-grid">
            <MovieCard
              v-for="movie in favorites"
              :key="movie.id"
              :movie="movie"
              @open="goDetail"
            />
          </div>
          <p v-if="favorites.length === 0" class="empty-tip">暂无收藏</p>
        </el-tab-pane>
        <el-tab-pane label="个人信息" name="profile">
          <el-form :model="userInfo" label-width="100px" class="profile-form">
            <el-form-item label="用户名">
              <el-input v-model="userInfo.username" disabled />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="userInfo.email" />
            </el-form-item>
            <el-form-item label="角色">
              <el-input v-model="userInfo.role" disabled />
            </el-form-item>
            <el-form-item>
              <el-button type="primary">保存修改</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script>
import MovieCard from '../components/MovieCard.vue'

export default {
  name: 'Personal',
  components: {
    MovieCard
  },
  data() {
    return {
      activeTab: 'history',
      favorites: [],
      userInfo: {
        username: localStorage.getItem('username') || '',
        email: '',
        role: localStorage.getItem('role') || 'USER'
      }
    }
  },
  methods: {
    goDetail(movie) {
      if (movie && movie.id != null) {
        this.$router.push({ name: 'MovieDetail', params: { id: String(movie.id) } })
      }
    }
  }
}
</script>

<style scoped>
.personal-page {
  min-height: calc(100vh - 52px);
  background: #f6f4ef;
  padding-bottom: 40px;
}

.inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
}

.page-head {
  padding: 24px 20px 8px;
}

.page-head h1 {
  margin: 0 0 6px;
  font-size: 22px;
  color: #222;
}

.sub {
  margin: 0;
  font-size: 13px;
  color: #888;
}

.content {
  margin: 12px auto 0;
  background: #fff;
  border-radius: 8px;
  padding: 24px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.movie-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(168px, 1fr));
  gap: 20px 16px;
}

.empty-tip {
  text-align: center;
  color: #999;
  padding: 40px;
}

.profile-form {
  max-width: 500px;
}
</style>
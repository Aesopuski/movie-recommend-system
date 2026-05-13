<template>
  <div class="admin-page">
    <div class="page-head inner">
      <h1>管理后台</h1>
      <p class="meta">
        <span>{{ username }}</span>
        <router-link to="/">返回首页</router-link>
      </p>
    </div>
    <div class="content inner">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="电影管理" name="movies">
          <div class="toolbar">
            <el-input
              v-model="searchKeyword"
              placeholder="搜索电影名称或导演"
              style="width: 300px"
              @keyup.enter="fetchMovies"
            />
            <el-button type="primary" @click="fetchMovies">搜索</el-button>
            <el-button type="success" @click="openMovieDialog()">添加电影</el-button>
          </div>

          <el-table :data="movies" border style="width: 100%; margin-top: 20px">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="title" label="电影名称" />
            <el-table-column prop="director" label="导演" />
            <el-table-column prop="score" label="评分" width="80" />
            <el-table-column prop="year" label="年份" width="80" />
            <el-table-column prop="country" label="国家" width="100" />
            <el-table-column label="操作" width="180">
              <template #default="scope">
                <el-button size="small" @click="openMovieDialog(scope.row)">编辑</el-button>
                <el-button size="small" type="danger" @click="deleteMovie(scope.row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            v-model:current-page="pageNum"
            :page-size="pageSize"
            :total="total"
            @current-change="fetchMovies"
            layout="total, prev, pager, next"
            style="margin-top: 20px"
          />
        </el-tab-pane>

        <el-tab-pane label="推荐策略" name="strategy">
          <div class="toolbar">
            <el-button type="success" @click="openStrategyDialog()">添加策略</el-button>
          </div>

          <el-table :data="strategies" border style="width: 100%; margin-top: 20px">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="name" label="策略名称" />
            <el-table-column prop="minScore" label="最低评分" width="100" />
            <el-table-column prop="yearPreference" label="年代偏好" width="120" />
            <el-table-column prop="genrePreference" label="类型偏好" width="120" />
            <el-table-column prop="status" label="状态" width="80">
              <template #default="scope">
                <el-tag :type="scope.row.status === 1 ? 'success' : 'info'">
                  {{ scope.row.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="200">
              <template #default="scope">
                <el-button size="small" @click="openStrategyDialog(scope.row)">编辑</el-button>
                <el-button
                  size="small"
                  type="success"
                  @click="activateStrategy(scope.row.id)"
                  v-if="scope.row.status !== 1"
                >
                  启用
                </el-button>
                <el-button size="small" type="danger" @click="deleteStrategy(scope.row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="movieDialogVisible" :title="movieForm.id ? '编辑电影' : '添加电影'" width="600px">
      <el-form :model="movieForm" label-width="100px">
        <el-form-item label="电影名称">
          <el-input v-model="movieForm.title" />
        </el-form-item>
        <el-form-item label="导演">
          <el-input v-model="movieForm.director" />
        </el-form-item>
        <el-form-item label="主演">
          <el-input v-model="movieForm.actors" type="textarea" />
        </el-form-item>
        <el-form-item label="评分">
          <el-input-number v-model="movieForm.score" :min="0" :max="10" :step="0.1" />
        </el-form-item>
        <el-form-item label="年份">
          <el-input-number v-model="movieForm.year" :min="1900" :max="2030" />
        </el-form-item>
        <el-form-item label="国家">
          <el-input v-model="movieForm.country" />
        </el-form-item>
        <el-form-item label="时长(分钟)">
          <el-input-number v-model="movieForm.duration" :min="1" />
        </el-form-item>
        <el-form-item label="海报URL">
          <el-input v-model="movieForm.posterUrl" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="movieForm.description" type="textarea" :rows="4" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="movieDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveMovie">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="strategyDialogVisible" :title="strategyForm.id ? '编辑策略' : '添加策略'" width="500px">
      <el-form :model="strategyForm" label-width="100px">
        <el-form-item label="策略名称">
          <el-input v-model="strategyForm.name" />
        </el-form-item>
        <el-form-item label="最低评分">
          <el-input-number v-model="strategyForm.minScore" :min="0" :max="10" :step="0.1" />
        </el-form-item>
        <el-form-item label="年代偏好">
          <el-select v-model="strategyForm.yearPreference" placeholder="请选择">
            <el-option label="全部" value="all" />
            <el-option label="2020年后" value="2020+" />
            <el-option label="2010年后" value="2010+" />
            <el-option label="2000年后" value="2000+" />
            <el-option label="90年代" value="1990s" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型偏好">
          <el-input v-model="strategyForm.genrePreference" placeholder="如: 动作,喜剧 或 all" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="strategyDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveStrategy">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { movieAPI, strategyAPI } from '../api/api.js'
import { ElMessage, ElMessageBox } from 'element-plus'

export default {
  name: 'Admin',
  data() {
    return {
      activeTab: 'movies',
      username: localStorage.getItem('username') || '',
      movies: [],
      strategies: [],
      searchKeyword: '',
      pageNum: 1,
      pageSize: 10,
      total: 0,
      movieDialogVisible: false,
      movieForm: {
        title: '',
        director: '',
        actors: '',
        score: 8.0,
        year: 2024,
        country: '',
        duration: 120,
        posterUrl: '',
        description: ''
      },
      strategyDialogVisible: false,
      strategyForm: {
        name: '',
        minScore: 8.0,
        yearPreference: 'all',
        genrePreference: 'all'
      }
    }
  },
  mounted() {
    this.fetchMovies()
    this.fetchStrategies()
  },
  methods: {
    async fetchMovies() {
      try {
        const res = await movieAPI.getMoviePage({
          pageNum: this.pageNum,
          pageSize: this.pageSize,
          keyword: this.searchKeyword
        })
        this.movies = res.data.records
        this.total = res.data.total
      } catch (error) {
        ElMessage.error('获取电影列表失败')
      }
    },
    async fetchStrategies() {
      try {
        const res = await strategyAPI.getAllStrategies()
        this.strategies = res.data
      } catch (error) {
        ElMessage.error('获取策略列表失败')
      }
    },
    openMovieDialog(movie = null) {
      if (movie) {
        this.movieForm = { ...movie }
      } else {
        this.movieForm = {
          title: '',
          director: '',
          actors: '',
          score: 8.0,
          year: 2024,
          country: '',
          duration: 120,
          posterUrl: '',
          description: ''
        }
      }
      this.movieDialogVisible = true
    },
    async saveMovie() {
      try {
        if (this.movieForm.id) {
          await movieAPI.updateMovie(this.movieForm)
          ElMessage.success('更新成功')
        } else {
          await movieAPI.addMovie(this.movieForm)
          ElMessage.success('添加成功')
        }
        this.movieDialogVisible = false
        this.fetchMovies()
      } catch (error) {
        ElMessage.error('保存失败')
      }
    },
    async deleteMovie(id) {
      try {
        await ElMessageBox.confirm('确定要删除这部电影吗？', '提示', {
          type: 'warning'
        })
        await movieAPI.deleteMovie(id)
        ElMessage.success('删除成功')
        this.fetchMovies()
      } catch (error) {
        if (error !== 'cancel') {
          ElMessage.error('删除失败')
        }
      }
    },
    openStrategyDialog(strategy = null) {
      if (strategy) {
        this.strategyForm = { ...strategy }
      } else {
        this.strategyForm = {
          name: '',
          minScore: 8.0,
          yearPreference: 'all',
          genrePreference: 'all'
        }
      }
      this.strategyDialogVisible = true
    },
    async saveStrategy() {
      try {
        if (this.strategyForm.id) {
          await strategyAPI.updateStrategy(this.strategyForm)
          ElMessage.success('更新成功')
        } else {
          await strategyAPI.addStrategy(this.strategyForm)
          ElMessage.success('添加成功')
        }
        this.strategyDialogVisible = false
        this.fetchStrategies()
      } catch (error) {
        ElMessage.error('保存失败')
      }
    },
    async activateStrategy(id) {
      try {
        await strategyAPI.activateStrategy(id)
        ElMessage.success('策略已启用')
        this.fetchStrategies()
      } catch (error) {
        ElMessage.error('操作失败')
      }
    },
    async deleteStrategy(id) {
      try {
        await ElMessageBox.confirm('确定要删除这个策略吗？', '提示', {
          type: 'warning'
        })
        await strategyAPI.deleteStrategy(id)
        ElMessage.success('删除成功')
        this.fetchStrategies()
      } catch (error) {
        if (error !== 'cancel') {
          ElMessage.error('删除失败')
        }
      }
    }
  }
}
</script>

<style scoped>
.admin-page {
  min-height: calc(100vh - 52px);
  background: #f6f4ef;
  padding-bottom: 40px;
}

.inner {
  max-width: 1400px;
  margin: 0 auto;
  padding: 0 20px;
}

.page-head {
  padding: 24px 20px 8px;
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  flex-wrap: wrap;
  gap: 12px;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.meta {
  margin: 0;
  font-size: 13px;
  color: #666;
  display: flex;
  gap: 16px;
  align-items: center;
}

.meta a {
  color: #227a63;
  text-decoration: none;
}

.meta a:hover {
  text-decoration: underline;
}

.content {
  margin: 12px auto 0;
  background: #fff;
  border-radius: 8px;
  padding: 24px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.toolbar {
  display: flex;
  gap: 10px;
  align-items: center;
}
</style>
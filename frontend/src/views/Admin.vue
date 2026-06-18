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
        <el-tabs v-model="activeTab" @tab-click="handleTabClick">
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
            <el-button type="warning" :loading="vectorSyncing" @click="syncVectorStore">同步候选池</el-button>
          </div>

          <el-table :data="movies" border style="width: 100%; margin-top: 20px">
            <el-table-column label="序号" width="60" type="index" :index="(index) => (pageNum - 1) * pageSize + index + 1" />
            <el-table-column prop="title" label="电影名称" />
            <el-table-column prop="director" label="导演" />
            <el-table-column prop="genre" label="类型" width="150" />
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
        <el-tab-pane label="数据大盘" name="dashboard">
          <div class="admin-charts">
            <div class="chart-box">
              <h3>全库题材分布</h3>
              <div id="adminGenreChart" style="height: 400px;"></div>
            </div>
            <div class="chart-box">
              <h3>全库评分占比</h3>
              <div id="adminScoreChart" style="height: 400px;"></div>
            </div>
          </div>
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
                <el-tag
                  class="strategy-status-tag"
                  :type="Number(scope.row.status) === 1 ? 'success' : 'info'"
                  :effect="Number(scope.row.status) === 1 ? 'light' : 'plain'"
                  @click="toggleStrategyStatus(scope.row)"
                >
                  {{ Number(scope.row.status) === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="230">
              <template #default="scope">
                <el-button size="small" @click="openStrategyDialog(scope.row)">编辑</el-button>
                <el-button
                  size="small"
                  :type="Number(scope.row.status) === 1 ? 'warning' : 'success'"
                  :loading="activatingStrategyId === scope.row.id"
                  :disabled="activatingStrategyId !== null"
                  @click="toggleStrategyStatus(scope.row)"
                >
                  {{ Number(scope.row.status) === 1 ? '禁用' : '启用' }}
                </el-button>
                <el-button size="small" type="danger" @click="deleteStrategy(scope.row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="系统监控" name="system">
          <div class="monitor-cards">
            <el-card class="box-card">
              <template #header><div class="card-header"><span>⚙️ JVM 内存使用</span></div></template>
              <div class="card-data">{{ sysStats.jvm_used_mb || 0 }} / {{ sysStats.jvm_total_mb || 0 }} MB</div>
              <el-progress :percentage="jvmPercent" :color="customColors" />
            </el-card>
            <el-card class="box-card">
              <template #header><div class="card-header"><span>🚀 Redis 内存占用</span></div></template>
              <div class="card-data" style="color: #409EFF;">{{ sysStats.redis_memory_used_human || 'N/A' }}</div>
            </el-card>
            <el-card class="box-card">
              <template #header><div class="card-header"><span>🎯 缓存命中总数</span></div></template>
              <div class="card-data" style="color: #67C23A;">{{ sysStats.redis_hits || 0 }} 次</div>
            </el-card>
            <el-card class="box-card">
              <template #header><div class="card-header"><span>⚠️ 缓存未命中总数</span></div></template>
              <div class="card-data" style="color: #E6A23C;">{{ sysStats.redis_misses || 0 }} 次</div>
            </el-card>
          </div>
          <div style="margin-top: 30px; text-align: center;">
            <el-button type="primary" size="large" @click="fetchSystemStats" :loading="sysLoading">🔄 刷新监控数据</el-button>
          </div>
        </el-tab-pane>

        <!-- 💡 新增：影评人审核 Tab -->
        <el-tab-pane label="影评人审核" name="criticApplications">
          <el-table :data="criticApps" border style="width: 100%; margin-top: 10px">
            <el-table-column prop="id" label="用户ID" width="100" />
            <el-table-column prop="username" label="申请人" width="180" />
            <el-table-column prop="email" label="邮箱" width="220" />
            <el-table-column prop="criticApplyReason" label="申请理由" />
            <el-table-column label="操作" width="220">
              <template #default="scope">
                <el-button size="small" type="primary" @click="viewUserReviews(scope.row)">审查评论</el-button>
                <el-button size="small" type="success" @click="handleCriticApp(scope.row.id, 'approve')">通过</el-button>
                <el-button size="small" type="danger" @click="handleCriticApp(scope.row.id, 'reject')">拒绝</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 💡 新增：举报审查 Tab -->
        <el-tab-pane label="举报审查" name="commentReports">
          <el-table :data="reports" border style="width: 100%; margin-top: 10px">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="movieTitle" label="电影名" width="180" />
            <el-table-column prop="authorName" label="原评论作者" width="120" />
            <el-table-column prop="comment" label="被举报评论内容" />
            <el-table-column prop="reporterName" label="举报人(影评人)" width="130" />
            <el-table-column prop="reason" label="举报理由" />
            <el-table-column label="操作" width="180">
              <template #default="scope">
                <el-button size="small" type="danger" @click="handleReport(scope.row.id, 'approve')">同意并删除</el-button>
                <el-button size="small" type="info" @click="handleReport(scope.row.id, 'reject')">忽略</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 💡 新增：审查用户所有评论弹窗 -->
    <el-dialog v-model="userReviewsDialogVisible" :title="`审查用户 ${reviewingUsername} 的所有历史评论`" width="750px">
      <el-table :data="reviewingUserReviews" border style="width: 100%">
        <el-table-column prop="movieTitle" label="电影" width="180" />
        <el-table-column prop="comment" label="评论内容" />
        <el-table-column prop="rating" label="评分" width="90">
          <template #default="scope">
            <span>{{ scope.row.rating || '未打分' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="180">
          <template #default="scope">
            <span>{{ new Date(scope.row.watchTime).toLocaleString() }}</span>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="userReviewsDialogVisible = false">关闭</el-button>
        <el-button type="success" @click="handleCriticAppFromDialog('approve')">审核通过</el-button>
        <el-button type="danger" @click="handleCriticAppFromDialog('reject')">拒绝申请</el-button>
      </template>
    </el-dialog>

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
        <el-form-item label="类型">
          <el-input v-model="movieForm.genre" placeholder="如：科幻,动作,冒险" />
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
        <el-button type="primary" :loading="saving" @click="saveMovie">保存</el-button>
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
import { movieAPI, strategyAPI, statsAPI, userAPI } from '../api/api.js'
import * as echarts from 'echarts'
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
      saving: false,
      vectorSyncing: false,
      activatingStrategyId: null,
      movieForm: {
        title: '',
        director: '',
        actors: '',
        score: 8.0,
        year: 2024,
        genre: '',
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
      },
      sysStats: {},
      sysLoading: false,
      customColors: [
        { color: '#5cb87a', percentage: 50 },
        { color: '#e6a23c', percentage: 80 },
        { color: '#f56c6c', percentage: 100 }
      ],
      criticApps: [],
      reports: [],
      userReviewsDialogVisible: false,
      reviewingUserId: null,
      reviewingUsername: '',
      reviewingUserReviews: []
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
        const strategies = Array.isArray(res.data) ? res.data : []
        this.strategies = strategies.map(strategy => ({
          ...strategy,
          status: Number(strategy.status || 0)
        }))
      } catch (error) {
        ElMessage.error('获取策略列表失败')
      }
    },

    // 监听 Tab 切换
    handleTabClick(tab) {
      if (tab.paneName === 'dashboard') {
        this.$nextTick(() => {
          this.initCharts()
        })
      } else if (tab.paneName === 'system') {
        this.fetchSystemStats()
      } else if (tab.paneName === 'criticApplications') {
        this.fetchCriticApps()
      } else if (tab.paneName === 'commentReports') {
        this.fetchReports()
      }
    },

    // 💡 管理员：获取影评人待审核列表
    async fetchCriticApps() {
      try {
        const res = await userAPI.getCriticApplications();
        if (res.data.success) {
          this.criticApps = res.data.data;
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        ElMessage.error("获取影评人申请列表失败");
      }
    },

    // 💡 管理员：审查待审核用户的所有历史评论
    async viewUserReviews(row) {
      this.reviewingUserId = row.id;
      this.reviewingUsername = row.username;
      try {
        const res = await userAPI.getUserReviewsForAdmin(row.id);
        if (res.data.success) {
          this.reviewingUserReviews = res.data.data;
          this.userReviewsDialogVisible = true;
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        ElMessage.error("获取用户历史评论失败");
      }
    },

    // 💡 管理员：审核影评人申请（通过或拒绝）
    async handleCriticApp(userId, action) {
      try {
        const res = await userAPI.reviewCriticApplication(userId, { action });
        if (res.data.success) {
          ElMessage.success(res.data.message || "操作成功");
          this.fetchCriticApps();
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        ElMessage.error("操作失败");
      }
    },

    // 💡 弹窗快捷处理
    async handleCriticAppFromDialog(action) {
      if (!this.reviewingUserId) return;
      await this.handleCriticApp(this.reviewingUserId, action);
      this.userReviewsDialogVisible = false;
    },

    // 💡 管理员：获取所有待审核举报评论
    async fetchReports() {
      try {
        const res = await movieAPI.getReports();
        if (res.data.success) {
          this.reports = res.data.data;
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        ElMessage.error("获取举报审查列表失败");
      }
    },

    // 💡 管理员：审核举报评论操作（同意删除评论或忽略举报）
    async handleReport(reportId, action) {
      try {
        const res = await movieAPI.handleReport(reportId, action);
        if (res.data.success) {
          ElMessage.success(res.data.message || "处理成功");
          this.fetchReports();
        } else {
          ElMessage.error(res.data.message);
        }
      } catch (e) {
        ElMessage.error("处理举报失败");
      }
    },

    // 渲染大盘图表的完整逻辑
    async initCharts() {
      const genreDom = document.getElementById('adminGenreChart');
      const scoreDom = document.getElementById('adminScoreChart');
      if (!genreDom || !scoreDom) return;

      const genreChart = echarts.init(genreDom);
      const scoreChart = echarts.init(scoreDom);

      try {
        // 发起并发请求，调用管理员专属的全局接口！
        const [gRes, sRes] = await Promise.all([
          statsAPI.getGlobalGenre(),
          statsAPI.getGlobalScore()
        ]);

        // 渲染全库题材饼图
        genreChart.setOption({
          tooltip: { trigger: 'item' },
          legend: { bottom: '5%', left: 'center' },
          series: [{
            name: '全库电影题材',
            type: 'pie',
            radius: ['40%', '70%'],
            avoidLabelOverlap: false,
            itemStyle: { borderRadius: 10, borderColor: '#fff', borderWidth: 2 },
            label: { show: false, position: 'center' },
            emphasis: { label: { show: true, fontSize: '20', fontWeight: 'bold' } },
            data: gRes.data
          }]
        });

        // 渲染全库评分柱状图 (颜色换成了管理员的专属蓝色 #409EFF)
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
            itemStyle: { color: '#409EFF' }
          }]
        });
      } catch (e) {
        ElMessage.error('加载大盘数据失败');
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
          genre: '',
          country: '',
          duration: 120,
          posterUrl: '',
          description: ''
        }
      }
      this.movieDialogVisible = true
    },
    async saveMovie() {
      if (this.saving) return; // 如果正在保存中，直接拦截多余点击
      this.saving = true;      // 锁上按钮，开始转圈圈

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
      } finally {
        this.saving = false;   // 无论成功失败，最后都要解锁按钮
      }
    },
    async syncVectorStore() {
      if (this.vectorSyncing) return;
      this.vectorSyncing = true;
      try {
        const res = await movieAPI.syncVectorStore();
        if (res.data.success) {
          ElMessage.success(res.data.message || '候选池同步完成');
        } else {
          ElMessage.error(res.data.message || '候选池同步失败');
        }
      } catch (error) {
        ElMessage.error('候选池同步失败');
      } finally {
        this.vectorSyncing = false;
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
    async toggleStrategyStatus(strategy) {
      const id = strategy?.id
      if (!id) return
      if (this.activatingStrategyId !== null) return

      const wasEnabled = Number(strategy.status) === 1
      this.activatingStrategyId = id
      try {
        const res = await strategyAPI.toggleStrategy(id)
        if (res.data === true || res.data?.success === true) {
          ElMessage.success(res.data?.message || (wasEnabled ? '策略已禁用' : '策略已启用'))
          await this.fetchStrategies()
        } else {
          ElMessage.error(res.data?.message || '策略状态切换失败，请刷新后重试')
        }
      } catch (error) {
        ElMessage.error('操作失败，请检查账号权限或稍后重试')
      } finally {
        this.activatingStrategyId = null
      }
    },
    async activateStrategy(id) {
      const strategy = this.strategies.find(item => item.id === id) || { id, status: 0 }
      await this.toggleStrategyStatus(strategy)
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
    },
    async fetchSystemStats() {
      this.sysLoading = true
      try {
        const res = await statsAPI.getSystemStats()
        if (res.data.success) {
          this.sysStats = res.data
        } else {
          ElMessage.error(res.data.message || '获取监控数据失败')
        }
      } catch (e) {
        ElMessage.error('网络请求失败')
      } finally {
        this.sysLoading = false
      }
    }
  },
  computed: {
    jvmPercent() {
      if (!this.sysStats.jvm_total_mb) return 0;
      return Math.round((this.sysStats.jvm_used_mb / this.sysStats.jvm_total_mb) * 100);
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

.strategy-status-tag {
  cursor: pointer;
  user-select: none;
}

.strategy-status-tag:hover {
  filter: brightness(0.96);
}

/*  新增图表大屏布局样式 */
.admin-charts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 30px;
  padding: 20px 0;
}

.chart-box {
  background: #fdfdfd;
  border: 1px solid #f0f0f0;
  border-radius: 12px;
  padding: 20px;
  transition: all 0.3s;
}

.chart-box:hover {
  box-shadow: 0 4px 12px rgba(0,0,0,0.05);
}

.chart-box h3 {
  margin-top: 0;
  font-size: 16px;
  color: #444;
  text-align: center;
}

/* 监控卡片样式 */
.monitor-cards {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
  margin-top: 10px;
}
.box-card {
  border-radius: 12px;
  text-align: center;
}
.card-header span {
  font-weight: bold;
  color: #555;
  font-size: 15px;
}
.card-data {
  font-size: 28px;
  font-weight: 900;
  color: #333;
  margin: 15px 0;
}
</style>

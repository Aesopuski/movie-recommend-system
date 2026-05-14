<template>
  <div class="personal-page">
    <div class="page-head inner">
      <h1>个人中心</h1>
      <p class="sub">管理偏好与数据洞察</p>
    </div>
    <div class="content inner">
      <el-tabs v-model="activeTab" @tab-click="handleTabClick">
        <el-tab-pane label="观影历史" name="history">...</el-tab-pane>
        <el-tab-pane label="我的收藏" name="favorites">...</el-tab-pane>

        <el-tab-pane label="数据洞察" name="charts">
          <div class="charts-container">
            <div class="chart-item">
              <h3>🎬 平台电影题材分布</h3>
              <div id="genreChart" style="width: 100%; height: 350px;"></div>
            </div>
            <div class="chart-item">
              <h3>⭐ 电影评分区间统计</h3>
              <div id="scoreChart" style="width: 100%; height: 350px;"></div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="个人信息" name="profile">...</el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script>
import MovieCard from '../components/MovieCard.vue'
import * as echarts from 'echarts' // 💡 引入 ECharts
import { statsAPI } from '../api/api.js'

export default {
  name: 'Personal',
  components: { MovieCard },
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
    handleTabClick(tab) {
      if (tab.paneName === 'charts') {
        // 切换到图表页时，延迟初始化以确保 DOM 已渲染
        this.$nextTick(() => {
          this.initCharts()
        })
      }
    },
    async initCharts() {
      // 1. 初始化饼图 (题材分布)
      const genreDom = document.getElementById('genreChart')
      const genreChart = echarts.init(genreDom)
      const gRes = await statsAPI.getGenreStats()

      genreChart.setOption({
        tooltip: { trigger: 'item' },
        legend: { bottom: '5%', left: 'center' },
        series: [{
          name: '电影题材',
          type: 'pie',
          radius: ['40%', '70%'], // 环形图更现代
          avoidLabelOverlap: false,
          itemStyle: { borderRadius: 10, borderColor: '#fff', borderWidth: 2 },
          label: { show: false, position: 'center' },
          emphasis: { label: { show: true, fontSize: '20', fontWeight: 'bold' } },
          data: gRes.data // 直接使用后端返回的 [{name: '科幻', value: 10}, ...]
        }]
      })

      // 2. 初始化柱状图 (评分分布)
      const scoreDom = document.getElementById('scoreChart')
      const scoreChart = echarts.init(scoreDom)
      const sRes = await statsAPI.getScoreStats()

      scoreChart.setOption({
        xAxis: {
          type: 'category',
          data: sRes.data.map(item => item.scoreLevel + '分段'),
          axisLabel: { color: '#666' }
        },
        yAxis: { type: 'value' },
        tooltip: { trigger: 'axis' },
        series: [{
          data: sRes.data.map(item => item.count),
          type: 'bar',
          showBackground: true,
          backgroundStyle: { color: 'rgba(180, 180, 180, 0.2)' },
          itemStyle: { color: '#227a63' } // 使用你的主色调
        }]
      })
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
.charts-container {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 30px;
  padding: 20px 0;
}

.chart-item {
  background: #fdfdfd;
  border: 1px solid #f0f0f0;
  border-radius: 12px;
  padding: 20px;
  transition: all 0.3s;
}

.chart-item:hover {
  box-shadow: 0 4px 12px rgba(0,0,0,0.05);
}

.chart-item h3 {
  margin-top: 0;
  font-size: 16px;
  color: #444;
  text-align: center;
}

/* 适配手机端，如果屏幕窄就变成一列 */
@media (max-width: 768px) {
  .charts-container { grid-template-columns: 1fr; }
}
</style>
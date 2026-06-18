<template>
  <div class="category-page inner">
    <div class="page-head">
      <h1>{{ titlePrefix }}：<span style="color: #227a63;">{{ currentKey }}</span></h1>
      <p class="sub">共找到 {{ movies.length }} 部相关电影</p>
    </div>

    <div class="movie-grid" v-if="movies.length > 0">
      <MovieCard v-for="m in movies" :key="m.id" :movie="m" @open="goDetail" />
    </div>
    <div v-else class="empty-tip">暂无相关电影数据。</div>
  </div>
</template>

<script>
import MovieCard from '../components/MovieCard.vue'
import { movieAPI } from '../api/api.js'

export default {
  name: 'Category',
  components: { MovieCard },
  data() {
    return {
      currentKey: '',
      titlePrefix: '类型频道',
      movies: []
    }
  },
  watch: {
    '$route'(to) { this.initLoad(); } // 💡 路由变化时（比如从点类型改点导演）重新加载
  },
  mounted() { this.initLoad(); },
  methods: {
    initLoad() {
      // 💡 根据当前路由的名字，判断是查分类、导演还是演员
      const routeName = this.$route.name;
      if (routeName === 'Category') {
        this.currentKey = this.$route.params.genre;
        this.titlePrefix = '类型频道';
        this.loadMovies(movieAPI.getMoviesByGenre);
      } else if (routeName === 'Director') {
        this.currentKey = this.$route.params.name;
        this.titlePrefix = '导演作品';
        this.loadMovies(movieAPI.getMoviesByDirector);
      } else if (routeName === 'Actor') {
        this.currentKey = this.$route.params.name;
        this.titlePrefix = '影星作品';
        this.loadMovies(movieAPI.getMoviesByActor);
      }
    },
    async loadMovies(apiFunc) {
      try {
        const res = await apiFunc(this.currentKey);
        this.movies = res.data || [];
      } catch (e) { this.$message.error('数据加载失败'); }
    },
    goDetail(movie) {
      this.$router.push({ name: 'MovieDetail', params: { id: String(movie.id) } });
    }
  }
}
</script>
<style scoped>
/* 保持原有的 Category 样式不变即可 */
.category-page { padding: 40px 20px; min-height: 80vh; }
.page-head { margin-bottom: 30px; border-bottom: 2px solid #eee; padding-bottom: 10px;}
.movie-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(168px, 1fr)); gap: 20px 16px; }
.empty-tip { text-align: center; color: #999; padding: 50px; font-size: 16px; }
</style>
<template>
  <div class="movie-card" @click="viewDetail">
    <div class="movie-poster">
      <img :src="movie.posterUrl || '/placeholder.png'" :alt="movie.title" />
      <div class="movie-score">{{ movie.score }}</div>
    </div>
    <div class="movie-info">
      <h3>{{ movie.title }}</h3>
      <p class="movie-director">{{ movie.director }}</p>
      <p class="movie-year"><template v-if="movie.year">{{ movie.year }} 年</template><template v-else>—</template></p>
    </div>
  </div>
</template>

<script>
export default {
  name: 'MovieCard',
  props: {
    movie: {
      type: Object,
      required: true
    }
  },
  methods: {
    viewDetail() {
      this.$emit('open', this.movie)
    }
  }
}
</script>

<style scoped>
.movie-card {
  border-radius: 4px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
  transition: transform 0.2s, box-shadow 0.2s;
  cursor: pointer;
}

.movie-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 6px 18px rgba(0, 0, 0, 0.12);
}

.movie-poster {
  position: relative;
  height: 232px;
  overflow: hidden;
}

.movie-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.movie-score {
  position: absolute;
  top: 8px;
  right: 8px;
  background: rgba(0, 0, 0, 0.55);
  color: #f5c518;
  padding: 4px 8px;
  border-radius: 4px;
  font-weight: 600;
  font-size: 13px;
}

.movie-info {
  padding: 10px 12px 12px;
}

.movie-info h3 {
  margin: 0 0 6px 0;
  font-size: 14px;
  color: #222;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.movie-director {
  margin: 0 0 5px 0;
  font-size: 13px;
  color: #666;
}

.movie-year {
  margin: 0;
  font-size: 13px;
  color: #999;
}
</style>
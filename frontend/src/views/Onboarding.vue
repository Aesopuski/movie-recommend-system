<template>
  <div class="onboarding-page">
    <div class="onboarding-box">
      <h2>定制你的专属观影 DNA 🧬</h2>
      <p class="subtitle">请选择您感兴趣的电影类型，我们将为您开启个性化推荐之旅</p>
      
      <div class="tags-container">
        <el-checkbox-group v-model="selectedTags" size="large">
          <el-checkbox-button v-for="tag in availableTags" :key="tag" :label="tag">
            {{ tag }}
          </el-checkbox-button>
        </el-checkbox-group>
      </div>

      <div class="actions">
        <el-button @click="skip">先跳过，随便逛逛</el-button>
        <el-button type="primary" :disabled="selectedTags.length === 0" :loading="saving" @click="savePreferences">
          开启智能推荐
        </el-button>
      </div>
    </div>
  </div>
</template>

<script>
import { userAPI } from '../api/api.js'
import { ElMessage } from 'element-plus'

export default {
  name: 'Onboarding',
  data() {
    return {
      availableTags: [
        '剧情', '喜剧', '动作', '科幻', '悬疑', '惊悚', 
        '爱情', '动画', '犯罪', '奇幻', '冒险', '历史'
      ],
      selectedTags: [],
      saving: false
    }
  },
  methods: {
    async savePreferences() {
      if (this.selectedTags.length === 0) return;
      this.saving = true;
      try {
        const tagsStr = this.selectedTags.join(',');
        await userAPI.updateProfile({ preferenceTags: tagsStr });
        ElMessage.success('配置成功！');
        this.$router.push('/');
      } catch (e) {
        ElMessage.error('保存偏好失败，请稍后重试');
      } finally {
        this.saving = false;
      }
    },
    skip() {
      this.$router.push('/');
    }
  }
}
</script>

<style scoped>
.onboarding-page {
  min-height: 100vh;
  display: flex;
  justify-content: center;
  align-items: center;
  background: linear-gradient(135deg, #fdfbfb 0%, #ebedee 100%);
}

.onboarding-box {
  width: 600px;
  padding: 50px;
  background: white;
  border-radius: 16px;
  box-shadow: 0 15px 35px rgba(0, 0, 0, 0.1);
  text-align: center;
}

h2 {
  color: #227a63;
  margin-bottom: 10px;
  font-size: 28px;
}

.subtitle {
  color: #666;
  margin-bottom: 30px;
}

.tags-container {
  margin-bottom: 40px;
}

/* 覆盖 Element Plus 的 checkbox-button 样式以变得更圆润 */
:deep(.el-checkbox-button__inner) {
  border-radius: 20px !important;
  border: 1px solid #dcdfe6 !important;
  margin: 5px;
  box-shadow: none !important;
}

:deep(.el-checkbox-button.is-checked .el-checkbox-button__inner) {
  background-color: #227a63;
  border-color: #227a63 !important;
  color: white;
}

.actions {
  display: flex;
  justify-content: center;
  gap: 20px;
}

.actions .el-button {
  padding: 12px 30px;
  font-size: 16px;
  border-radius: 24px;
}
</style>

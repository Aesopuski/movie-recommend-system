<template>
  <div class="ai-chat" :class="{ 'open': isOpen }">
    <div class="chat-header" @click="toggleChat">
      <h3>AI 推荐助手</h3>
      <span>{{ isOpen ? '▼' : '▲' }}</span>
    </div>
    <div class="chat-body" v-if="isOpen">
      <div class="chat-messages" ref="messagesContainer">
        <div v-for="(msg, index) in messages" :key="index" :class="['message', msg.type]">
          <div class="message-content" v-html="formatMessage(msg.content)"></div>
        </div>
      </div>
      <div class="chat-input">
        <input
            v-model="inputMessage"
            @keyup.enter="sendMessage"
            placeholder="告诉我你喜欢的电影类型..."
        />
        <button @click="sendMessage" :disabled="sending">发送</button>
      </div>
    </div>
  </div>
</template>

<script>
import { chatAPI } from '../api/api.js'
import { marked } from 'marked'
import DOMPurify from 'dompurify'

export default {
  name: 'AiChat',
  data() {
    return {
      isOpen: false,
      messages: [],
      inputMessage: '',
      // 💡 魔法1：每次打开都优先从本地缓存读取记忆 ID
      sessionId: localStorage.getItem('dify_session_id') || '',
      sending: false
    }
  },
  async mounted() {
    const token = localStorage.getItem('token');
    if (token) {
      try {
        const res = await chatAPI.getHistory();

        // 1. 恢复聊天气泡
        if (res.data && res.data.messages && res.data.messages.length > 0) {
          this.messages = res.data.messages.map(m => ({
            content: m.message,
            type: m.role === 'user' ? 'user' : 'ai'
          }));
          this.scrollToBottom();
        }

        // 2. 💡 恢复 AI 的大脑记忆钥匙！
        if (res.data && res.data.sessionId) {
          this.sessionId = res.data.sessionId;
          localStorage.setItem('dify_session_id', this.sessionId);
          console.log("成功恢复历史记忆，当前 SessionId:", this.sessionId);
        } else {
          // 如果没有历史记录，就把本地的撕掉，防止错乱
          this.sessionId = '';
          localStorage.removeItem('dify_session_id');
        }

      } catch (e) {
        console.error("加载云端记忆失败", e);
      }
    }
  },
  methods: {
    toggleChat() {
      this.isOpen = !this.isOpen
    },

    // 💡 修复3配套：引入成熟安全的 Markdown 渲染器
    formatMessage(text) {
      if (!text) return '';
      // 使用 marked 解析 markdown，并用 DOMPurify 净化生成的 HTML，防止 XSS 攻击
      const rawHtml = marked.parse(text);
      return DOMPurify.sanitize(rawHtml);
    },

    async sendMessage() {
      if (!this.inputMessage.trim() || this.sending) return

      const message = this.inputMessage
      this.messages.push({ type: 'user', content: message })
      this.inputMessage = ''
      this.sending = true
      this.scrollToBottom()

      const aiMessageIndex = this.messages.push({ type: 'ai', content: '' }) - 1

      try {
        let url = `/api/chat/stream?message=${encodeURIComponent(message)}`
        if (this.sessionId) {
          url += `&sessionId=${encodeURIComponent(this.sessionId)}`
        }

        const response = await fetch(url, {
          method: 'GET',
          headers: {
            'Authorization': `Bearer ${localStorage.getItem('token')}`
          }
        })

        const reader = response.body.getReader()
        const decoder = new TextDecoder('utf-8')


        let buffer = ''

        while (true) {
          const { done, value } = await reader.read()
          if (done) break

          // 把新收到的字节拼接到缓冲区
          buffer += decoder.decode(value, { stream: true })
          const lines = buffer.split('\n')

          //  核心：把最后一行（极大概率是不完整的半截数据）弹出来，留到下一次循环再拼
          buffer = lines.pop()

          for (const line of lines) {
            if (line.startsWith('data:')) {
              const dataStr = line.substring(5).trim()
              if (!dataStr) continue


              let contentToAppend = ''
              try {
                const dataObj = JSON.parse(dataStr)
                if (dataObj !== null && typeof dataObj === 'object') {
                  if (dataObj.conversation_id && !this.sessionId) {
                    this.sessionId = dataObj.conversation_id
                    localStorage.setItem('dify_session_id', this.sessionId)
                  }
                  if (dataObj.answer) contentToAppend = dataObj.answer
                } else {
                  contentToAppend = String(dataObj)
                }
              } catch (e) {
                contentToAppend = dataStr
              }

              if (contentToAppend && contentToAppend !== '[DONE]') {
                this.messages[aiMessageIndex].content += contentToAppend
                this.scrollToBottom()
              }
            }
          }
        } // <--- while 循环到这里结束，意味着 AI 打字打完了

        // ===================================================================
       //新增：等 AI 完全回答完毕后，把这段对话打包存入 MySQL 云端！
        // ===================================================================
        // ===================================================================
        // 💡 新增：等 AI 完全回答完毕后，把这段对话打包存入 MySQL 云端！
        // ===================================================================
        const aiFinalText = this.messages[aiMessageIndex].content;
        if (this.sessionId && aiFinalText) {
          try {
            console.log("👉 准备存入数据库的 sessionId:", this.sessionId);

            // 💡 核心修复：必须加上 await，否则网络报错会被吞掉！
            await chatAPI.saveChat({ message: message, role: 'user', conversationId: this.sessionId });
            await chatAPI.saveChat({ message: aiFinalText, role: 'assistant', conversationId: this.sessionId });

            console.log("✅ 云端保存成功！去数据库看看吧！");
          } catch (saveError) {
            console.error('❌ 保存云端聊天记录失败:', saveError);
          }
        }

      } catch (error) {
        console.error('Chat error:', error)
        this.messages[aiMessageIndex].content = '网络请求失败，请稍后再试。'
      } finally {
        this.sending = false
        this.scrollToBottom()
      }
    },

    scrollToBottom() {
      this.$nextTick(() => {
        const container = this.$refs.messagesContainer
        if (container) {
          container.scrollTop = container.scrollHeight
        }
      })
    }
  }
}
</script>

<style scoped>
  /* 悬浮窗主体：增加毛玻璃效果和更柔和的阴影 */
.ai-chat {
  position: fixed;
  bottom: 30px;
  right: 30px;
  width: 380px;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
  border-radius: 20px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.5);
  z-index: 1000;
  overflow: hidden;
  transition: all 0.3s cubic-bezier(0.25, 0.8, 0.25, 1);
  transform-origin: bottom right;
}

/* 隐藏时的动画 */
.ai-chat:not(.open) {
  height: 60px; /* 只显示头部 */
  border-radius: 30px;
  width: 180px;
}

.ai-chat:not(.open):hover {
  transform: scale(1.05);
}

/* 头部：与你的网站主色调(墨绿色)保持一致 */
.chat-header {
  padding: 16px 20px;
  background: linear-gradient(135deg, #2d6a5a, #3ea88b);
  color: white;
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  user-select: none;
}

.chat-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
}

.chat-header span {
  font-size: 12px;
  background: rgba(255, 255, 255, 0.2);
  padding: 4px 8px;
  border-radius: 12px;
}

/* 聊天区域背景 */
.chat-body {
  height: 450px;
  display: flex;
  flex-direction: column;
  background: #f8f9fa;
}

.chat-messages {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
}

/* 滚动条美化 */
.chat-messages::-webkit-scrollbar { width: 6px; }
.chat-messages::-webkit-scrollbar-thumb { background: #ccc; border-radius: 3px; }

/* 消息气泡基础样式 */
.message {
  margin-bottom: 20px;
  display: flex;
  animation: fadeIn 0.3s ease-in-out;
}

@keyframes fadeIn {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: translateY(0); }
}

.message-content {
  max-width: 85%;
  padding: 12px 16px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

/* 用户气泡：墨绿色主题 */
.message.user { justify-content: flex-end; }
.message.user .message-content {
  background: #2d6a5a;
  color: white;
  border-radius: 18px 18px 4px 18px;
}

/* AI气泡：纯白极简 */
.message.ai { justify-content: flex-start; }
.message.ai .message-content {
  background: white;
  color: #333;
  border-radius: 18px 18px 18px 4px;
  border: 1px solid #eee;
}

/* 输入框区域 */
.chat-input {
  display: flex;
  padding: 15px;
  background: white;
  border-top: 1px solid #f0f0f0;
}

.chat-input input {
  flex: 1;
  padding: 12px 20px;
  border: 1px solid #e0e0e0;
  border-radius: 24px;
  outline: none;
  font-size: 14px;
  background: #f8f9fa;
  transition: border 0.2s;
}

.chat-input input:focus {
  border-color: #2d6a5a;
  background: white;
}

.chat-input button {
  margin-left: 12px;
  padding: 0 20px;
  background: #2d6a5a;
  color: white;
  border: none;
  border-radius: 24px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
  transition: all 0.2s;
}

.chat-input button:hover:not(:disabled) {
  background: #1e4a3f;
  transform: translateY(-1px);
}

.chat-input button:disabled {
  background: #a8c4bc;
  cursor: not-allowed;
}

/* Markdown 加粗高亮 */
:deep(.message-content strong) {
  color: #d32f2f;
  font-weight: 700;
}
</style>
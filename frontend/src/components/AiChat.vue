<template>
  <div class="ai-chat" :class="{ 'open': isOpen }">
    <div class="chat-header" @click="toggleChat">
      <h3>AI 推荐助手</h3>
      <span>{{ isOpen ? '▼' : '▲' }}</span>
    </div>
    <div class="chat-body" v-if="isOpen">
      <div class="chat-messages" ref="messagesContainer">
        <div v-for="(msg, index) in messages" :key="index" :class="['message', msg.type]">
          <div class="message-content">{{ msg.content }}</div>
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

export default {
  name: 'AiChat',
  data() {
    return {
      isOpen: false,
      messages: [],
      inputMessage: '',
      sessionId: '',
      sending: false
    }
  },
  methods: {
    toggleChat() {
      this.isOpen = !this.isOpen
    },
    sendMessage() {
      if (!this.inputMessage || this.sending) return

      const message = this.inputMessage
      this.messages.push({ type: 'user', content: message })
      this.inputMessage = ''
      this.sending = true

      this.scrollToBottom()

      try {
        const eventSource = chatAPI.streamChat(message, this.sessionId || '')

        let aiContent = ''
        this.messages.push({ type: 'ai', content: '' })

        eventSource.onmessage = (event) => {
          aiContent += event.data
          const lastMsg = this.messages[this.messages.length - 1]
          lastMsg.content = aiContent
          this.scrollToBottom()
        }

        eventSource.onerror = (error) => {
          // 检查连接状态：如果状态是 CLOSED (2)，说明是后端正常关闭
          if (eventSource.readyState === EventSource.CLOSED) {
            console.log('SSE 连接正常关闭');
          } else {
            console.error('SSE Error:', error);
          }
          eventSource.close();
          this.sending = false; // 记得在这里把状态改回来
        };

        eventSource.onclose = () => {
          eventSource.close();
          this.sending = false;
          if (!this.sessionId) {
            this.sessionId = Date.now().toString();
          }
        };

        // 如果你有 onmessage 处理，也写在这里...

      } catch (error) { // ✅ 注意这里：大括号后面直接接 catch，没有逗号！
        console.error('Chat error:', error);
        this.sending = false;
        this.messages.push({
          type: 'ai',
          content: '抱歉，发送消息时出现错误。'
        });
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
.ai-chat {
  position: fixed;
  bottom: 20px;
  right: 20px;
  width: 350px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
  z-index: 1000;
  overflow: hidden;
}

.chat-header {
  padding: 15px;
  background: linear-gradient(135deg, #409eff, #66b1ff);
  color: white;
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.chat-header h3 {
  margin: 0;
  font-size: 16px;
}

.chat-body {
  height: 400px;
  display: flex;
  flex-direction: column;
}

.chat-messages {
  flex: 1;
  padding: 15px;
  overflow-y: auto;
  background: #f9f9f9;
}

.message {
  margin-bottom: 15px;
  display: flex;
}

.message.user {
  justify-content: flex-end;
}

.message.ai {
  justify-content: flex-start;
}

.message-content {
  max-width: 80%;
  padding: 10px 15px;
  border-radius: 18px;
  line-height: 1.4;
  word-break: break-word;
}

.message.user .message-content {
  background: #409eff;
  color: white;
  border-bottom-right-radius: 4px;
}

.message.ai .message-content {
  background: white;
  color: #333;
  border-bottom-left-radius: 4px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
}

.chat-input {
  display: flex;
  padding: 15px;
  border-top: 1px solid #eee;
  background: white;
}

.chat-input input {
  flex: 1;
  padding: 10px 15px;
  border: 1px solid #ddd;
  border-radius: 20px;
  outline: none;
  font-size: 14px;
}

.chat-input input:focus {
  border-color: #409eff;
}

.chat-input button {
  margin-left: 10px;
  padding: 10px 20px;
  background: #409eff;
  color: white;
  border: none;
  border-radius: 20px;
  cursor: pointer;
  font-size: 14px;
}

.chat-input button:disabled {
  background: #ccc;
  cursor: not-allowed;
}
</style>
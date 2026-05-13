# 电影推荐系统

基于 Spring Boot + Vue 3 + Dify AI 的智能电影推荐系统

## 项目架构

```
movie-recommend-system/
├── backend/                 # 后端 Spring Boot 项目
│   ├── src/main/java/com/movie/
│   │   ├── config/         # 配置类 (Security, JWT, Async)
│   │   ├── controller/     # REST API 控制器
│   │   ├── entity/         # 实体类
│   │   ├── mapper/         # MyBatis-Plus Mapper
│   │   ├── service/        # 业务逻辑服务
│   │   └── utils/          # 工具类
│   └── src/main/resources/
│       ├── application.yml  # 应用配置
│       └── db/schema.sql    # 数据库脚本
├── frontend/               # 前端 Vue 3 项目
│   ├── src/
│   │   ├── api/            # API 接口封装
│   │   ├── components/     # 公共组件
│   │   ├── views/          # 页面组件
│   │   ├── App.vue         # 根组件
│   │   ├── main.js         # 入口文件
│   │   └── router.js       # 路由配置
│   └── package.json
└── docs/                   # 项目文档
```

## 模块说明

### 1. 后端业务中台模块 (Spring Boot)

#### 用户与权限子模块
- 技术栈: Spring Security + JWT
- 功能: 用户注册、登录、Token 生成
- 角色: ADMIN (管理员) / USER (普通用户)

#### 电影业务子模块
- 技术栈: MyBatis-Plus + MySQL
- 功能: 电影信息 CRUD 操作

#### Dify 代理服务 (核心)
- 使用 RestTemplate 调用 Dify Chat-messages 接口
- 流式转发 (SSE): 使用 SseEmitter 实现打字机效果
- Dify 地址: http://192.168.96.101/v1

#### 推荐规则适配器
- 将管理端设置的策略转化为 Dify inputs 参数

### 2. AI 智能引擎模块 (Dify)

- 知识库管理 (RAG): 电影元数据向量存储
- 推荐工作流: 意图分类 -> 变量提取 -> RAG检索 -> LLM生成

### 3. 前端交互模块 (Vue 3 + Element Plus)

- 瀑布流展示热门/推荐电影
- AI 聊天悬浮窗 (EventSource SSE)
- 个人中心: 观影历史、收藏列表
- 管理后台: 电影管理、推荐策略编辑

### 4. 数据治理与同步模块

- 全量/增量同步脚本
- MySQL 与 Dify 知识库同步

### 5. 数据库设计 (MySQL)

- sys_user: 用户表
- movie_info: 电影信息表
- movie_category: 电影分类表
- user_history: 用户观影历史
- user_favorite: 用户收藏表
- recommend_strategy: 推荐策略表
- chat_history: AI对话记录表

## 快速启动

### 环境要求

- JDK 17+
- Node.js 16+
- MySQL 8.0+
- Maven 3.6+

### 后端启动

1. 创建数据库并执行脚本:
```sql
mysql -u root -p < backend/src/main/resources/db/schema.sql
```

2. 修改 application.yml 中的数据库配置

3. 启动后端:
```bash
cd backend
mvn spring-boot:run
```

### 前端启动

```bash
cd frontend
npm install
npm run dev
```

### 访问地址

- 前端: http://localhost:5173
- 后端: http://localhost:8080
- 默认管理员账号: admin / admin123

## API 接口

### 认证接口
- POST /api/auth/register - 用户注册
- POST /api/auth/login - 用户登录
- GET /api/auth/user - 获取当前用户

### 电影接口
- GET /api/movies/hot - 热门电影
- GET /api/movies/recommended - 推荐电影
- GET /api/movies/new - 最新电影
- GET /api/movies/search - 搜索电影
- GET /api/movies/page - 分页查询

### AI 对话接口
- GET /api/chat/stream - SSE 流式对话

### 策略管理接口
- GET /api/strategy - 获取所有策略
- PUT /api/strategy/{id}/activate - 启用策略
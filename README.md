# 🎬 智能电影推荐系统

> 基于 Spring Boot + Vue 3 的全栈电影推荐平台，融合 **多路混合推荐算法**、**Milvus 向量检索**、**Dify 大模型对话** 与 **RAG 增强生成**，为用户提供个性化的观影推荐体验。

---

## 📑 目录

- [系统架构](#-系统架构)
- [核心功能](#-核心功能)
- [技术栈](#-技术栈)
- [项目结构](#-项目结构)
- [环境要求](#-环境要求)
- [快速启动](#-快速启动)
- [配置说明](#-配置说明)
- [数据库设计](#-数据库设计)
- [推荐算法](#-推荐算法)
- [API 接口](#-api-接口)
- [角色与权限](#-角色与权限)
- [默认账号](#-默认账号)

---

## 🏗 系统架构

```
┌─────────────────────────────────────────────────────┐
│                   Frontend (Vue 3 + Vite)            │
│  ┌──────────┐ ┌───────────┐ ┌──────────┐ ┌────────┐ │
│  │ 首页展示  │ │ 电影详情   │ │ 个人中心  │ │ 管理台 │ │
│  └──────────┘ └───────────┘ └──────────┘ └────────┘ │
│          ┌──────────────────────┐                    │
│          │  AI 推荐助手 (悬浮窗) │                    │
│          └──────────────────────┘                    │
└──────────────────┬──────────────────────────────────┘
                   │  Vite Proxy (/api → :8080)
┌──────────────────▼──────────────────────────────────┐
│              Backend (Spring Boot 3.2)               │
│  ┌────────────────────────────────────────────────┐  │
│  │           REST Controllers (6个)                │  │
│  │  Auth · Movie · Chat · User · Stats · Strategy │  │
│  └────────────────────┬───────────────────────────┘  │
│  ┌────────────────────▼───────────────────────────┐  │
│  │              Service Layer (10个)               │  │
│  │  SmartRecommend · UserCF · RAG · Dify          │  │
│  │  VectorStore · Embedding · MovieReview ...      │  │
│  └──────┬──────────────┬──────────────┬───────────┘  │
│         │              │              │              │
│  ┌──────▼──────┐ ┌─────▼─────┐ ┌─────▼──────┐      │
│  │   MySQL     │ │  Milvus   │ │   Redis    │      │
│  │ (业务数据)   │ │ (向量检索) │ │  (缓存)    │      │
│  └─────────────┘ └───────────┘ └────────────┘      │
│         │                              │             │
│  ┌──────▼──────┐              ┌────────▼────────┐   │
│  │ MyBatis-Plus│              │  Dify LLM API   │   │
│  └─────────────┘              └─────────────────┘   │
└─────────────────────────────────────────────────────┘
```

---

## ✨ 核心功能

### 🎯 推荐系统
| 功能 | 说明 |
|---|---|
| **混合智能推荐** | 向量语义检索 + 关键词匹配 + 用户画像加权的多路召回与融合排序 |
| **基于内容的召回** | 解析用户偏好标签，对电影类型做特征匹配与评分加权 |
| **协同过滤推荐** | 基于 Jaccard 相似度的 User-CF 算法，挖掘品味相近用户的收藏 |
| **RAG 增强对话** | Milvus 向量召回候选池 → 拼接 Prompt → Dify 大模型生成推荐理由 |
| **负反馈降权** | 用户拉黑的电影及同类型影片自动降权，AI 对话中也会规避 |
| **冷启动处理** | 新用户通过偏好标签引导（Onboarding），无标签时兜底推荐高分电影 |
| **可配置推荐策略** | 管理员可创建/切换推荐策略（最低评分、年代偏好、类型偏好） |

### 💬 AI 对话
- 集成 **Dify** 大语言模型平台，支持 SSE 流式输出（打字机效果）
- 聊天记录持久化到 MySQL，跨会话恢复对话上下文
- Markdown 渲染 + DOMPurify 安全净化

### 🎬 电影管理
- 电影 CRUD（管理员/编辑角色）
- 多维度搜索：片名、导演、主演、类型
- 分类浏览、导演/演员作品页
- 分页查询与高分/新片筛选

### 👤 用户系统
- JWT 认证 + Spring Security 鉴权
- 四级角色体系：普通用户 / 管理员 / 编辑 / 专业电影人
- 用户画像：偏好标签、性别、生日、签名等完整个人资料
- 影评人认证申请流程（用户申请 → 管理员审批）

### 📝 社区互动
- 影评发表与删除（支持评分 + 文字短评）
- 评论点赞/点踩
- 影评人举报 → 管理员审核处理
- 专业电影人评论区展示「电影人」徽章

### 📊 数据统计
- 个人画像：类型偏好分布、评分分布（ECharts 可视化）
- 管理员大盘：全局类型分布、评分分布
- 系统监控统计

### ❤️ 个人中心
- 收藏夹管理（一键收藏/取消）
- 观影历史记录
- 不感兴趣（拉黑）列表
- 我的影评汇总

---

## 🛠 技术栈

### 后端
| 技术 | 版本 | 用途 |
|---|---|---|
| **Spring Boot** | 3.2.0 | 应用框架 |
| **Spring Security** | — | 认证与授权 |
| **MyBatis-Plus** | 3.5.5 | ORM 数据访问 |
| **MySQL** | 8.0+ | 关系型数据库 |
| **Redis** | — | 缓存层 |
| **Milvus** | 2.4.4 | 向量数据库（语义检索） |
| **Dify** | — | 大模型对话平台（RAG） |
| **OpenAI Embedding** | text-embedding-3-small | 文本向量化（1536 维） |
| **JWT (jjwt)** | 0.11.5 | Token 认证 |
| **OkHttp** | 4.12.0 | HTTP 客户端 |
| **Lombok** | 1.18.28 | 代码简化 |
| **Java** | 17 | 运行环境 |

### 前端
| 技术 | 版本 | 用途 |
|---|---|---|
| **Vue 3** | 3.5.13 | 前端框架 |
| **Vue Router** | 5.0.4 | 路由管理 |
| **Vite** | 6.0.5 | 构建工具 |
| **Element Plus** | 2.5.16 | UI 组件库 |
| **Axios** | 1.7.9 | HTTP 请求 |
| **ECharts** | 6.0.0 | 数据可视化 |
| **marked** | 18.0.3 | Markdown 解析 |
| **DOMPurify** | 3.4.3 | XSS 防护 |

---

## 📁 项目结构

```
movie-recommend-system/
├── backend/                          # 后端 Spring Boot 项目
│   ├── pom.xml                       # Maven 依赖配置
│   └── src/main/
│       ├── java/com/movie/
│       │   ├── Application.java      # 启动入口 (@EnableCaching)
│       │   ├── algorithm/
│       │   │   └── RecommendEngine.java        # 基于内容的召回算法
│       │   ├── config/
│       │   │   ├── SecurityConfig.java         # Spring Security 配置
│       │   │   ├── JwtAuthenticationFilter.java# JWT 过滤器
│       │   │   ├── MilvusConfig.java           # Milvus 向量库连接配置
│       │   │   ├── AsyncConfig.java            # 异步线程池 (AI 聊天)
│       │   │   └── WebConfig.java              # 跨域/静态资源配置
│       │   ├── controller/
│       │   │   ├── AuthController.java         # 登录/注册
│       │   │   ├── MovieController.java        # 电影 CRUD + 影评 + 举报
│       │   │   ├── ChatController.java         # AI 对话 (SSE 流式)
│       │   │   ├── UserController.java         # 用户中心 + 影评人认证
│       │   │   ├── StatisticsController.java   # 数据统计 (个人/管理)
│       │   │   └── StrategyController.java     # 推荐策略管理
│       │   ├── dto/
│       │   │   ├── MovieReviewDto.java         # 影评展示 DTO
│       │   │   └── MovieReviewRequest.java     # 影评提交请求
│       │   ├── entity/                         # 数据库实体 (9 个)
│       │   │   ├── User.java
│       │   │   ├── Movie.java
│       │   │   ├── UserFavorite.java
│       │   │   ├── UserHistory.java
│       │   │   ├── ChatHistory.java
│       │   │   ├── RecommendStrategy.java
│       │   │   ├── CommentReport.java
│       │   │   ├── ReviewLikeDislike.java
│       │   │   └── MovieCategory.java
│       │   ├── mapper/                         # MyBatis-Plus Mapper (9 个)
│       │   ├── security/
│       │   │   └── UserRoles.java              # 角色常量定义
│       │   ├── service/
│       │   │   ├── SmartRecommendService.java  # ★ 混合推荐核心
│       │   │   ├── UserCFRecommendService.java # ★ 协同过滤推荐
│       │   │   ├── RagService.java             # ★ RAG 增强生成
│       │   │   ├── DifyService.java            # ★ Dify 大模型对接
│       │   │   ├── VectorStoreService.java     # ★ Milvus 向量存储
│       │   │   ├── EmbeddingService.java       # ★ 文本向量化
│       │   │   ├── MovieService.java           # 电影业务逻辑
│       │   │   ├── MovieReviewService.java     # 影评业务逻辑
│       │   │   ├── UserService.java            # 用户业务逻辑
│       │   │   └── RecommendStrategyService.java # 推荐策略管理
│       │   └── utils/
│       │       ├── JwtUtil.java                # JWT 工具类
│       │       └── Result.java                 # 统一返回封装
│       └── resources/
│           ├── application.yml                 # 应用配置
│           └── db/
│               └── schema.sql                  # 数据库初始化脚本
│
└── frontend/                         # 前端 Vue 3 项目
    ├── package.json
    ├── vite.config.js                # Vite 配置 (代理 /api → :8080)
    ├── index.html
    └── src/
        ├── main.js                   # 入口文件
        ├── App.vue                   # 根组件 (导航栏 + 路由)
        ├── router.js                 # 路由配置 (含鉴权守卫)
        ├── api/
        │   └── api.js                # API 接口封装 (Axios)
        ├── components/
        │   ├── MovieCard.vue         # 电影卡片组件
        │   └── AiChat.vue            # AI 推荐助手悬浮窗
        └── views/
            ├── Home.vue              # 首页 (搜索 + Tab切换 + 影片网格)
            ├── MovieDetail.vue       # 电影详情 (影评区)
            ├── Login.vue             # 登录页
            ├── Register.vue          # 注册页
            ├── Onboarding.vue        # 新用户偏好引导
            ├── Personal.vue          # 个人中心 (收藏/历史/画像)
            ├── Admin.vue             # 管理后台 (片库/用户/策略/举报)
            └── Category.vue          # 分类/导演/演员 筛选页
```

---

## 📋 环境要求

| 依赖 | 最低版本 | 说明 |
|---|---|---|
| **JDK** | 17 | Spring Boot 3.x 要求 |
| **Node.js** | 18+ | Vite 6 要求 |
| **MySQL** | 8.0+ | 关系型数据库 |
| **Redis** | 6.0+ | 缓存服务 |
| **Milvus** | 2.4+ | 向量数据库（可选，缺失时降级为关键词召回） |
| **Dify** | — | 大模型平台（可选，缺失时 AI 对话不可用） |

---

## 🚀 快速启动

### 1. 克隆项目

```bash
git clone <仓库地址>
cd movie-recommend-system
```

### 2. 初始化数据库

```sql
-- 在 MySQL 中执行初始化脚本
source backend/src/main/resources/db/schema.sql
```

> 该脚本会自动创建 `movie_recommend` 数据库、所有表、默认推荐策略、预设账号及示例影片。

### 3. 启动后端

```bash
cd backend

# 方式一：使用 Maven Wrapper
./mvnw spring-boot:run

# 方式二：使用系统 Maven
mvn spring-boot:run
```

> 后端默认启动在 `http://localhost:8080`

### 4. 启动前端

```bash
cd frontend

# 安装依赖
npm install

# 启动开发服务器
npm run dev
```

> 前端默认启动在 `http://localhost:5173`，已配置 Vite 代理转发 `/api` 和 `/posters` 到后端。

### 5. 访问系统

浏览器打开 `http://localhost:5173` 即可使用。

---

## ⚙️ 配置说明

所有配置项均在 `backend/src/main/resources/application.yml` 中，支持环境变量覆盖：

| 配置项 | 环境变量 | 默认值 | 说明 |
|---|---|---|---|
| MySQL 主机 | `DB_HOST` | `localhost` | 数据库地址 |
| MySQL 端口 | `DB_PORT` | `3306` | 数据库端口 |
| MySQL 数据库名 | `DB_NAME` | `movie_recommend` | 数据库名称 |
| MySQL 用户名 | `DB_USERNAME` | `root` | 数据库用户 |
| MySQL 密码 | `DB_PASSWORD` | — | 数据库密码 |
| JWT 密钥 | `JWT_SECRET` | 内置默认值 | JWT 签名密钥（生产环境务必修改） |
| JWT 过期时间 | `JWT_EXPIRATION_MS` | `86400000` (24h) | Token 有效期（毫秒） |
| Dify API Key | `DIFY_API_KEY` | — | Dify 平台应用密钥 |
| Dify Base URL | `DIFY_BASE_URL` | — | Dify API 地址 |
| Embedding API Key | `EMBEDDING_OPENAI_API_KEY` | — | OpenAI 兼容的 Embedding 密钥 |
| Embedding Model | `EMBEDDING_OPENAI_MODEL` | `text-embedding-3-small` | 向量化模型 |
| Embedding Base URL | `EMBEDDING_OPENAI_BASE_URL` | — | Embedding API 地址 |
| Milvus 主机 | 配置文件直接指定 | — | 向量数据库地址 |
| Milvus 端口 | 配置文件直接指定 | `19530` | 向量数据库端口 |
| Redis 主机 | 配置文件直接指定 | — | Redis 地址 |

> **提示**：Milvus 和 Dify 为可选依赖。未配置 Embedding API Key 时，向量检索自动降级为 MySQL 关键词召回；未配置 Dify API Key 时，AI 对话功能不可用，但不影响其他推荐功能。

---

## 🗄 数据库设计

系统使用 MySQL 作为主数据库，包含以下核心表：

| 表名 | 说明 | 关键字段 |
|---|---|---|
| `sys_user` | 用户表 | username, password, role, preference_tags, critic_status |
| `movie_info` | 电影信息表 | title, director, actors, score, genre, year, poster_url |
| `movie_category` | 电影分类关联表 | movie_id, category_name |
| `user_favorite` | 用户收藏表 | user_id, movie_id (联合唯一) |
| `user_history` | 观影历史/影评表 | user_id, movie_id, rating, comment |
| `recommend_strategy` | 推荐策略表 | name, min_score, year_preference, genre_preference, status |
| `chat_history` | AI 对话记录表 | user_id, session_id, user_message, ai_response |
| `comment_report` | 评论举报表 | review_id, reporter_id, reason, status |
| `review_like_dislike` | 评论点赞/点踩表 | review_id, user_id, type |

---

## 🧠 推荐算法

系统实现了三层推荐架构：

### 1. 基于内容的召回（Content-Based Recall）

```
用户偏好标签 ──→ 与电影类型做交集匹配 ──→ 匹配数 × 10 + 电影评分 ──→ 排序取 Top N
```

- 解析用户 `preference_tags`（如 "科幻,悬疑"）
- 对每部电影的 `genre` 计算标签交集，匹配一个标签加 10 分
- 叠加电影本身评分作为质量权重
- 冷启动兜底：无标签用户直接返回高分电影

### 2. 协同过滤推荐（User-CF）

```
当前用户收藏集 ──→ Jaccard 相似度计算 ──→ 相似用户喜欢但我没看过的 ──→ 加权排序
```

- 基于 **Jaccard 杰卡德相似度** 衡量用户间的品味相近程度
- 将相似用户收藏的、但当前用户未看过的电影作为候选
- 多个相似用户共同喜欢的电影得分更高

### 3. 混合智能推荐（Smart Recommend）

```
Milvus 向量召回 ──┐
                  ├──→ 合并去重 ──→ 多维度打分 ──→ 融合排序 ──→ Top N
MySQL 关键词召回 ──┘

打分维度：
  ├── 基础分 = 电影评分 × 0.35
  ├── 文本匹配分 (标题/描述/导演命中)
  ├── 类型匹配分
  ├── 收藏加权 (+10)
  ├── 偏好标签加权 (+15)
  ├── 历史观影加权 (+5)
  ├── 向量相似度排名加权
  └── 负反馈降权 (拉黑电影 -100，同类型 -2)
```

### 4. RAG 增强对话推荐

```
用户提问 ──→ Milvus 语义向量检索 + MySQL 兜底 ──→ 候选池
         ──→ 过滤黑名单 ──→ 拼接 System Prompt + 候选上下文
         ──→ Dify LLM 生成自然语言推荐 (SSE 流式输出)
```

- 支持 Blocking 和 Streaming 两种模式
- 自动注入推荐策略（最低评分阈值）
- 黑名单电影在候选池和 Prompt 层双重过滤

---

## 📡 API 接口

### 认证模块 `/api/auth`
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/register` | 用户注册 |
| POST | `/login` | 用户登录（返回 JWT） |
| GET | `/user` | 获取当前用户信息 |

### 电影模块 `/api/movies`
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/hot` | 热门电影列表 |
| GET | `/recommended` | 高分精选 |
| GET | `/new` | 最新上映 |
| GET | `/smart-recommend` | 混合智能推荐 |
| GET | `/user-cf-recommend` | 协同过滤推荐 |
| GET | `/search` | 关键词搜索 |
| GET | `/page` | 分页查询 |
| GET | `/category` | 按类型筛选 |
| GET | `/search/director` | 按导演搜索 |
| GET | `/search/actor` | 按主演搜索 |
| GET | `/{id}` | 电影详情 |
| POST | `/` | 新增电影 (ADMIN/EDITOR) |
| PUT | `/{id}` | 编辑电影 (ADMIN/EDITOR) |
| DELETE | `/{id}` | 删除电影 (ADMIN/EDITOR) |
| GET | `/{id}/reviews` | 获取影评列表 |
| POST | `/{id}/reviews` | 发表影评 |
| DELETE | `/reviews/{id}` | 删除影评 |
| POST | `/reviews/{id}/like-dislike` | 点赞/点踩 |
| POST | `/reviews/{id}/report` | 举报评论 (PROFESSIONAL) |
| POST | `/vector/sync` | 全量同步 Milvus 候选池 |
| POST | `/{id}/vector/sync` | 单部同步 Milvus |

### AI 对话模块 `/api/chat`
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/stream` | SSE 流式对话 |
| GET | `/rag/stream` | RAG + 流式对话 |
| GET | `/rag` | RAG 对话（阻塞） |
| GET | `/history` | 获取聊天历史 |
| POST | `/save` | 保存聊天记录 |

### 用户模块 `/api/user`
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/profile` | 获取个人资料 |
| PUT | `/profile` | 更新个人资料 |
| POST | `/favorite/{movieId}` | 收藏/取消收藏 |
| POST | `/history/{movieId}` | 添加观影记录 |
| POST | `/dislike/{movieId}` | 拉黑/取消拉黑 |
| GET | `/favorites` | 收藏列表 |
| GET | `/history` | 观影历史 |
| GET | `/blacklist` | 黑名单列表 |
| GET | `/reviews` | 我的影评 |
| POST | `/apply-critic` | 申请影评人认证 |
| GET | `/critic-status` | 认证状态查询 |

### 推荐策略模块 `/api/strategy`
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/` | 所有策略列表 |
| GET | `/active` | 当前激活策略 |
| POST | `/` | 新增策略 |
| PUT | `/{id}` | 编辑策略 |
| DELETE | `/{id}` | 删除策略 |
| PUT | `/{id}/toggle` | 启用/禁用策略 |

### 统计模块 `/api/stats`
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/personal/genre` | 个人类型偏好分布 |
| GET | `/personal/score` | 个人评分分布 |
| GET | `/global/genre` | 全局类型分布 |
| GET | `/global/score` | 全局评分分布 |
| GET | `/system` | 系统统计概览 |

---

## 🔐 角色与权限

| 角色 | 标识 | 权限范围 |
|---|---|---|
| **普通用户** | `USER` | 浏览、搜索、收藏、评论、AI 对话 |
| **管理员** | `ADMIN` | 全部权限 + 用户管理 + 举报审核 + 影评人审批 |
| **编辑** | `EDITOR` | 片库维护 + 推荐策略管理 + Milvus 同步 |
| **专业电影人** | `PROFESSIONAL` | 普通用户权限 + 评论区「电影人」徽章 + 举报评论 |

---

## 🔑 默认账号

数据库初始化脚本已预置以下账号：

| 用户名 | 密码 | 角色 |
|---|---|---|
| `admin` | `admin123` | 管理员 |
| `editor` | `editor123` | 编辑 |
| `filmpro` | `pro123` | 专业电影人 |

> ⚠️ **安全提示**：生产环境中请务必修改默认密码和 JWT 密钥。

---

## 📜 License

本项目为毕业设计作品，仅供学习参考。

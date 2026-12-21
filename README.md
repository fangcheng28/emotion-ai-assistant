# 心晴小筑 · AI 情感陪伴助手（Emotion AI Assistant）

一款基于 **Spring Boot 3 + Vue 3 + DeepSeek 大模型** 构建的全栈情感陪伴与情绪洞察应用。  
系统不仅能以多种自定义人设与用户进行流式共情对话，还能在每轮对话前实时识别用户的情绪状态、情绪积极度评分与触发诱因，并将情绪轨迹沉淀为可视化的个人情绪洞察看板。

---

## 核心特性

1. **双阶段情绪编排（情绪诊断 → 共情流式回复）**
   - **阶段一（JSON 模式）**：结合最近 3 条对话上下文调用 DeepSeek JSON 模式，精准提取 `primaryEmotion`、`emotionTags`、`emotionScore(1~10)`、`triggers` 与 `suggestedTopic`；内置 Markdown 代码块清洗与异常降级兜底（失败时降级为中性情绪，不中断主对话）。
   - **阶段二（SSE 流式模式）**：将 AI 角色人设、实时情绪洞察与最近 10 条上下文动态注入 System Prompt，通过 `SseEmitter` 依次推送 `event: emotion` → `event: delta` → `event: done`，实现低首字延迟的“打字机”体验。
   - **断连止损**：监听 `SseEmitter` 的 `onCompletion` / `onTimeout` / `onError` 回调，客户端中途断开或点击「停止生成」时立即 `dispose()` 取消上游 `WebClient` 订阅，节省大模型 Token 消耗。
2. **AI 角色与语气工坊**
   - 内置 4 个系统预设角色（温柔治愈师、幽默损友、理性导师、元气加油站），支持用户自由创建自定义人设与语气。
   - 完善的权限与引用保护：禁止删除系统预设角色，且当自定义角色正被活跃会话引用时禁止删除。
3. **个人情绪洞察看板**
   - 支持近 7 / 14 / 30 天维度切换，单次返回总体概览、主情绪环形分布图、连续补全日期的每日情绪趋势折线图、高频诱因 Top 5 与近期情绪日记。
   - `chat_message` 表通过适度反范式冗余 `user_id` 并建立 `(user_id, sender, created_at)` 联合索引，避免多表 `JOIN`，直接命中索引范围扫描。
4. **无状态 JWT 鉴权与丝滑前端体验**
   - 基于 `JwtUtil` + `JwtInterceptor`（实现 `AsyncHandlerInterceptor` 防止异步 SSE 请求 `ThreadLocal` 泄漏）+ BCrypt 密码加密。
   - 温暖治愈浅色风界面，支持首句自动截取前 10 字生成会话标题、面板切换与多会话独立草稿保留。

---

## 技术栈

| 层级 | 技术选型 |
| :--- | :--- |
| **后端** | Java 21、Spring Boot 3.3.5、Spring WebMVC、Spring WebFlux（仅 `WebClient`）、MyBatis-Plus 3.5.7、JJWT 0.12.6、MySQL 8 |
| **大模型** | DeepSeek OpenAI 兼容接口（`deepseek-chat`） |
| **前端** | Vue 3.5、Vite 6、Vue Router 4、Element Plus 2.9、Axios、ECharts 5、原生 `fetch` + `ReadableStream`（SSE） |

---

## 核心对话流程

```mermaid
sequenceDiagram
    participant U as Vue 3 前端
    participant C as ChatController / ChatService
    participant E as EmotionAnalysisService
    participant D as DeepSeek API
    participant DB as MySQL 8

    U->>C: POST /api/chat/stream (Bearer JWT)
    C->>DB: 校验会话归属 & 读取角色与最近 10 条消息
    C-->>U: 返回 SseEmitter (异步执行，释放 Tomcat 线程)
    C->>E: 阶段一：情绪分析（当前句 + 最近 3 条上下文）
    E->>D: chat/completions (json_object)
    D-->>E: 结构化情绪 JSON（失败自动降级兜底）
    C->>DB: 保存 USER 消息及情绪字段；首句自动更新会话标题
    C-->>U: SSE event: emotion（前端即时渲染情绪卡片）
    C->>D: 阶段二：chat/completions (stream=true, 动态 System Prompt)
    loop 逐块流式输出
        D-->>C: delta.content
        C-->>U: SSE event: delta（打字机渲染）
    end
    C->>DB: 保存完整 AI 回复 & 更新会话活跃时间
    C-->>U: SSE event: done
```

---

## 项目目录结构

```text
emotion-ai-assistant/
├── backend/                     # Spring Boot 3 后端
│   └── src/main/java/com/emotion/assistant/
│       ├── client/              # DeepSeekClient（JSON 非流式 + SSE 流式）
│       ├── common/              # Result、BusinessException、GlobalExceptionHandler、JwtUtil、UserContext
│       ├── config/              # JwtInterceptor、WebMvcConfig、WebClientConfig、PasswordConfig
│       ├── controller/          # Auth / AiRole / ChatSession / Chat / EmotionStats / Health
│       ├── dto/                 # 请求体与视图对象
│       ├── entity/              # User / AiRole / ChatSession / ChatMessage
│       ├── mapper/              # MyBatis-Plus BaseMapper
│       └── service/             # 核心业务编排与情绪统计聚合
├── frontend/                    # Vue 3 + Vite 前端
│   └── src/
│       ├── api/                 # Axios 拦截器封装 + 原生 fetch SSE 客户端
│       ├── components/          # ChatPanel / EmotionDashboard / RoleManagerDialog
│       ├── router/              # Vue Router 与登录守卫
│       ├── styles/              # 温暖治愈主题变量
│       ├── utils/               # JWT 本地存储工具
│       └── views/               # AuthView（登录注册）/ WorkspaceView（主工作台）
└── sql/
    └── init.sql                 # MySQL 建表语句与 4 个系统预设角色初始化脚本
```

---

## 核心 API 一览

| 模块 | 方法 | 路径 | 说明 |
| :--- | :--- | :--- | :--- |
| 健康检查 | `GET` | `/api/health` | 服务健康状态检测 |
| 用户认证 | `POST` | `/api/auth/register` | 用户注册并返回 JWT |
| 用户认证 | `POST` | `/api/auth/login` | 用户登录并返回 JWT |
| 用户认证 | `GET` | `/api/auth/me` | 获取当前登录用户信息 |
| AI 角色 | `GET` | `/api/roles` | 查询系统预设 + 当前用户自定义角色 |
| AI 角色 | `POST` | `/api/roles` | 创建自定义 AI 角色 |
| AI 角色 | `DELETE` | `/api/roles/{id}` | 删除自定义角色（含系统角色与会话引用保护） |
| 会话管理 | `GET` | `/api/sessions` | 获取当前用户会话列表（按活跃时间倒序） |
| 会话管理 | `POST` | `/api/sessions` | 创建新会话 |
| 会话管理 | `PUT` | `/api/sessions/{id}/role` | 切换会话绑定的 AI 角色 |
| 会话管理 | `DELETE` | `/api/sessions/{id}` | 逻辑删除会话 |
| 会话管理 | `GET` | `/api/sessions/{id}/messages` | 查询会话历史消息（含情绪诊断结果） |
| 核心对话 | `POST` | `/api/chat/stream` | 双阶段情绪分析 + SSE 流式共情回复 |
| 情绪看板 | `GET` | `/api/emotions/stats?days=7` | 情绪统计与每日趋势分析（支持 1~90 天） |

---

## 本地快速启动

### 1. 初始化数据库
在 MySQL 8 中执行 [sql/init.sql](sql/init.sql) 创建表结构与 4 个系统预设角色（确保 `application.yml` 中的数据库名与实际创建的库名一致）。

### 2. 配置本地私密参数
复制 `backend/src/main/resources/application-local.yaml.example` 为 `application-local.yaml`（已被 `.gitignore` 忽略，不会提交到 Git），填入本地数据库密码与 DeepSeek API Key：

```yaml
spring:
  datasource:
    username: root
    password: your_mysql_password

app:
  deepseek:
    api-key: sk-your-deepseek-api-key
```

### 3. 启动后端
在 IntelliJ IDEA 中运行 `EmotionAssistantApplication`，默认监听 `http://localhost:8080`。

### 4. 启动前端
```bash
cd frontend
npm install
npm run dev
```
浏览器访问 `http://localhost:5173` 即可注册体验（Vite 已配置 `/api` 代理转发至 `http://localhost:8080`）。

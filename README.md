# 非遗数字展馆（Living Heritage）

> 非物质文化遗产数字展馆系统：展品、传承人、专题展览的数字化录入、审核与发布，媒体分片上传，参观预约与核销，以及评论、收藏和数据统计。

英文名 **Living Heritage**，代码仓库名 `Living-Heritage`。

---

## 目录

- [功能概览](#功能概览)
- [技术栈](#技术栈)
- [目录结构](#目录结构)
- [角色与权限](#角色与权限)
- [内容审核流程](#内容审核流程)
- [快速开始](#快速开始)
- [前端页面](#前端页面)
- [接口概览](#接口概览)
- [实现要点](#实现要点)
- [常见问题](#常见问题)

---

## 功能概览

### 前台（访客 / 普通用户）

- **首页**：平台数据总览、分类入口、精选展品、专题展览、传承人、热门排行、分类分布、预约入口。
- **展品**：关键词搜索、分类 / 保护级别 / 地区筛选、多种排序、分页；详情页展示图文介绍、相关传承人、收藏与评论。
- **传承人**：搜索、级别 / 地区筛选、排序、分页；详情展示生平介绍、关联展品与评论。
- **专题展览**：搜索、排序、分页；详情按展出顺序展示展览动线与每站解说。
- **用户中心**：注册 / 登录；我的收藏（按类型筛选、取消收藏）；我的预约（预约参观时段、查看预约码、取消预约）；个人资料、修改密码、我的评论（含被隐藏原因、删除）。
- **评论**：在展品 / 传承人 / 展览详情页发表与删除自己的评论。

### 后台（内容编辑 / 审核员 / 管理员）

- **工作台**：按角色展示数据概览、待审核数量、内容状态分布、角色与评论构成。
- **内容管理**：展品、传承人、展览三类内容的新建、编辑、提交审核、删除草稿、下架；富文本编辑器支持插入媒体；传承人支持关联展品；展览支持展品编排（上移 / 下移 / 移除 / 解说）；展示发布信息与审核记录。
- **审核台**：待审核任务（按类型、关键词筛选）、审核日志查询；审核详情按上次通过版本逐字段对比（富文本渲染预览 / 查看源码）、审核历史；通过或驳回（驳回必填原因）。
- **评论管理**：按类型、状态、关键词筛选，隐藏（需原因）/ 恢复显示 / 删除。
- **媒体库**：拖拽或点击上传，浏览器端计算 MD5，支持秒传 / 断点续传；分片上传与合并；类型筛选、搜索、预览、复制地址、删除（被引用时禁止删除）。
- **系统管理（ADMIN）**：用户管理（新建、角色变更、启用 / 禁用、重置密码）、分类字典、预约时段（新建、编辑、启停、删除、按日期范围批量生成）、预约核销（输入预约码核销 / 查看预约详情）、数据统计（内容与用户分布、审核统计、预约趋势图表）。

---

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 25、Spring Boot 4.2.0、Spring Web MVC、Spring Data JPA、Spring Security + JWT（jjwt）、Bean Validation、Lombok |
| 后端工具 | MySQL Connector/J、MinIO Java SDK、jsoup（HTML 清洗）、Thumbnailator（缩略图） |
| 数据库 | MySQL 8（`heritage_museum`，JPA `ddl-auto: update` 自动建表） |
| 对象存储 | MinIO（存储图片、音频、视频文件本体） |
| 前端 | Next.js 16.5.2（App Router、Cache Components / Partial Prerendering）、React 19.3.1、TypeScript 5、axios、CSS Modules |
| 前端工程 | pnpm 12、ESLint 10（`eslint-config-next`） |
| 运行环境 | Docker（MinIO）、JDK 25、Node.js 20+、MySQL 8 |

---

## 目录结构

```
implement/
├── .env                       敏感配置（docker compose 与后端共用，不提交）
├── .gitignore                 忽略密钥、日志、依赖、构建产物等
├── docker-compose.yml         MinIO 容器编排
├── README.md
├── backend/                   Spring Boot 后端
│   ├── pom.xml                Maven 依赖
│   ├── mvnw / mvnw.cmd        Maven Wrapper
│   ├── 测试数据初始化.sql      可选的演示数据脚本
│   └── src/main/
│       ├── java/com/heritage/museum/
│       │   ├── HeritageMuseumApplication.java
│       │   ├── common/        统一返回 Result、分页 PageResult、HTML 清洗、文件签名校验、密码规则、查询分页工具
│       │   ├── config/        Security、CORS、MinIO、上传配置；管理员与默认分类初始化
│       │   ├── controller/    REST 接口：前台 /api/**，后台 /api/admin/**
│       │   ├── dto/           请求体与视图对象（含审核差异、统计等）
│       │   ├── entity/        JPA 实体与枚举（角色、状态、级别等）
│       │   ├── exception/     业务异常与全局异常处理
│       │   ├── repository/    Spring Data JPA 仓库
│       │   ├── security/      JWT 生成 / 校验、认证过滤器
│       │   └── service/       业务逻辑：内容管理、审核、媒体、预约、统计、清理定时任务
│       └── resources/
│           └── application.yml
└── frontend/                  Next.js 前端
    ├── package.json
    ├── next.config.ts         /api 代理到 http://localhost:8080
    ├── public/
    └── src/
        ├── app/
        │   ├── (public)/      前台页面（首页、展品、传承人、展览、登录注册、收藏、预约、个人中心）
        │   └── admin/         管理后台页面（工作台、内容管理、审核台、评论、媒体、用户、分类、时段、核销、统计）
        ├── components/        通用组件（Header/Footer、Modal、Confirm、Toast、分页、富文本、媒体上传/选择、图表等）
        ├── lib/               类型定义、axios 封装、鉴权、日期/文案工具、浏览器端 MD5
        └── services/          按模块拆分的接口调用（content / personal / admin / media）
```

---

## 角色与权限

| 角色 | 说明 |
|---|---|
| 访客 | 浏览已发布内容、分类、开放时段、公开统计、评论；可注册 / 登录 |
| USER | 普通注册用户：收藏、评论、预约参观、修改个人密码 |
| EDITOR | 内容编辑：新建 / 修改 / 提交 / 删除自己创建的内容，上传媒体；后台仅可见自己创建的展品 / 传承人 / 展览 |
| AUDITOR | 审核员：查看全部内容，审核通过 / 驳回、下架已发布内容，管理评论 |
| ADMIN | 系统管理员：用户与角色、分类字典、预约时段、预约核销、数据统计；同样可审核、下架 |

权限分三层控制：

1. **URL 级**：`SecurityConfig` 配置公开接口与需要登录的路径。
2. **方法级**：Controller 上 `@PreAuthorize` 限定角色（内容写操作仅 EDITOR，下架仅 AUDITOR / ADMIN，审核台与评论管理仅 AUDITOR / ADMIN，用户 / 分类 / 时段 / 核销 / 统计仅 ADMIN）。
3. **业务级**：Service 内校验归属（编辑只能操作自己创建的内容）、状态流转合法性、乐观锁版本号、预约名额与重复预约等。

前端同样按「角色 + 创建者 + 状态 + 是否发布过」判断按钮显隐：没有权限的操作不显示按钮，只提供「查看」入口；后台导航菜单按角色过滤，直接访问无权限的后台页面会显示 403。

---

## 内容审核流程

展品、传承人、展览三类内容共用同一套状态机：

```
DRAFT 草稿 ──提交──> PENDING 待审核 ──通过──> PUBLISHED 已发布 ──下架──> OFFLINE 已下架
   ^                    │                                                │
   │                    └──驳回──> REJECTED 已驳回 ─────────────────────┘
   └──────────────────── 修改并保存后回到草稿 <────────────────────────────┘
```

- 草稿、已驳回、已下架内容可由创建者编辑；**已发布内容需先下架才能修改**；待审核内容不可修改。
- 驳回时必须填写原因；编辑在详情页与审核记录中可见驳回原因。
- 提交审核时保存版本快照，审核台按上次通过版本逐字段对比。
- 每次流转都会写审核日志；审核决策需携带当前 `version`，版本冲突返回 `409`，前端自动拉取最新详情。
- 只有从未发布过的草稿 / 已驳回内容可删除；发布过的内容只能下架，保留关联数据。
- 媒体与内容引用关系在保存时同步：富文本中的图片 / 视频 / 音频及封面等会被记录，引用计数为 0 的媒体可删除或被定时任务清理。

---

## 快速开始

### 前置条件

- JDK 25（Maven Wrapper 随项目提供，无需单独安装 Maven）
- Node.js 20+、pnpm 12
- Docker（运行 MinIO）
- MySQL 8（默认 `localhost:3306`，数据库 `heritage_museum` 首次连接自动创建）

### 1. 配置 `.env`

在 `implement/` 根目录创建 `.env`（`KEY=VALUE` 格式），后端启动时通过 `spring.config.import` 从上一级目录读取：

| 变量 | 必填 | 说明 |
|---|---|---|
| `MINIO_ROOT_USER` | 是 | MinIO 账号，docker compose 与后端共用 |
| `MINIO_ROOT_PASSWORD` | 是 | MinIO 密码 |
| `DB_PASSWORD` | 是 | MySQL 密码 |
| `APP_JWT_SECRET` | 是 | JWT 签名密钥（推荐 Base64，至少 32 字节） |
| `DB_USERNAME` | 否 | MySQL 用户名，默认 `root` |
| `MINIO_ENDPOINT` | 否 | MinIO 地址，默认 `http://localhost:9000` |
| `APP_ADMIN_INITIAL_PWD` | 否 | 管理员 `admin` 的初始密码；不设置则随机生成并打印到后端日志 |
| `APP_CHUNK_DIR` | 否 | 分片上传临时目录，默认 `./data/chunks` |

示例：

```dotenv
DB_USERNAME=root
DB_PASSWORD=your_mysql_password
APP_JWT_SECRET=your_base64_secret_at_least_32_bytes
MINIO_ROOT_USER=minioadmin
MINIO_ROOT_PASSWORD=your_minio_password
APP_ADMIN_INITIAL_PWD=your_admin_password
```

### 2. 启动 MinIO

```bash
cd implement
docker compose up -d
```

- API 端口 `9000`（后端连接用），控制台 `http://localhost:9001`
- 首次使用后端会自动创建存储桶 `heritage-media`

### 3. 启动 MySQL

确保本机 MySQL 8 已运行并开放 `3306`；库名 `heritage_museum` 会自动创建，表结构由 JPA 自动维护。

可选：导入 `backend/测试数据初始化.sql` 快速获得演示数据。

### 4. 启动后端

```bash
cd implement/backend     # 必须从 backend 目录启动，才能读到 ../.env
./mvnw spring-boot:run   # Windows PowerShell / CMD 使用 .\mvnw.cmd spring-boot:run
```

- 服务地址：`http://localhost:8080`
- 首次启动会创建管理员 `admin`（密码取 `APP_ADMIN_INITIAL_PWD`，否则见日志）与默认分类
- 打包：`./mvnw clean package`，产物位于 `target/`

### 5. 启动前端

```bash
cd implement/frontend
pnpm install
pnpm dev
```

- 访问：`http://localhost:3000`（后端 CORS 默认只允许该地址）
- 生产构建：`pnpm build` 后 `pnpm start`；代码检查：`pnpm lint`
- 前端通过 `next.config.ts` 的 `rewrites` 把 `/api/*` 代理到 `http://localhost:8080`，浏览器同源访问，无跨域问题

> 提示：同一份 `.next` 目录不要同时跑 `next dev` 和 `next build`；切换前先停掉 dev 进程并删除 `.next`，避免 Turbopack 缓存冲突。

---

## 前端页面

### 前台

| 路由 | 页面 |
|---|---|
| `/` | 首页（数据总览、精选展品、专题展览、传承人、热门排行、分类分布） |
| `/items`、`/items/[id]` | 展品列表（搜索 / 筛选 / 排序 / 分页）、展品详情 |
| `/inheritors`、`/inheritors/[id]` | 传承人列表、传承人详情（含关联展品） |
| `/exhibitions`、`/exhibitions/[id]` | 展览列表、展览详情（展出动线与解说） |
| `/login`、`/register` | 登录、注册（支持 `redirect` 回跳） |
| `/favorites` | 我的收藏 |
| `/reservations` | 预约参观与我的预约 |
| `/profile` | 个人中心（资料、修改密码、我的评论） |

### 管理后台

| 路由 | 页面 | 可访问角色 |
|---|---|---|
| `/admin` | 工作台 / 数据概览 | EDITOR、AUDITOR、ADMIN |
| `/admin/items`、`/admin/items/[id]` | 展品管理 / 编辑器（`create` 为新建） | EDITOR、AUDITOR、ADMIN（写操作仅 EDITOR） |
| `/admin/inheritors`、`/admin/inheritors/[id]` | 传承人管理 / 编辑器 | 同上 |
| `/admin/exhibitions`、`/admin/exhibitions/[id]` | 展览管理 / 编辑器（展品编排） | 同上 |
| `/admin/media` | 媒体库与分片上传 | EDITOR、ADMIN |
| `/admin/audits` | 审核台、审核日志 | AUDITOR、ADMIN |
| `/admin/comments` | 评论管理 | AUDITOR、ADMIN |
| `/admin/users` | 用户管理 | ADMIN |
| `/admin/categories` | 分类字典 | ADMIN |
| `/admin/slots` | 预约时段（含批量生成） | ADMIN |
| `/admin/reservations` | 预约核销 | ADMIN |
| `/admin/stats` | 数据统计 | ADMIN |

---

## 接口概览

统一返回结构：`{ "code": 0, "message": "success", "data": ... }`，`code = 0` 表示成功，否则等于对应 HTTP 状态码语义；分页数据为 `{ records, total, page, size }`（`page` 从 1 开始）。需要登录的接口在请求头携带 `Authorization: Bearer <token>`。

### 认证与用户（`/api/auth`）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login`、`/api/auth/register` | 登录、注册（公开） |
| GET / PUT | `/api/auth/me`、`/api/auth/password` | 当前用户信息、修改密码（登录 / 修改后旧 token 失效并返回新 token） |

### 公开浏览（无需登录）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/items`、`/api/items/{id}` | 已发布展品列表、详情（含浏览量 +1） |
| GET | `/api/inheritors`、`/api/inheritors/{id}` | 已发布传承人列表、详情（含关联展品） |
| GET | `/api/exhibitions`、`/api/exhibitions/{id}` | 已发布展览列表、详情（含展出顺序） |
| GET | `/api/categories` | 启用的分类 |
| GET | `/api/slots`、`/api/slots/{id}` | 开放预约的时段（含剩余名额） |
| GET | `/api/comments` | 按内容查询评论 |
| GET | `/api/stats/public/overview`、`/ranking`、`/distribution` | 公开统计：总览、排行榜、分类 / 级别 / 地区分布 |
| GET | `/api/media/{id}/stream`、`/api/media/{id}/thumbnail` | 媒体流（支持 Range）与缩略图，供 `<img>` / `<video>` / `<audio>` 直接加载 |

### 登录用户（USER 及以上）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET / POST / DELETE | `/api/favorites`、`/api/favorites/status`、`/api/favorites/mine`、`/api/favorites/{type}/{targetId}` | 收藏列表、状态、我的收藏、添加、取消 |
| GET / POST / DELETE | `/api/comments`、`/api/comments/mine`、`/api/comments/{id}` | 发表评论、我的评论、删除自己的评论 |
| GET / POST | `/api/slots`、`/api/reservations` | 预约时段列表、提交预约 |
| GET / POST | `/api/reservations/mine`、`/api/reservations/{id}/cancel` | 我的预约、取消预约 |

### 媒体上传（EDITOR、ADMIN）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/media/check` | 秒传 / 断点续传检查（按 MD5 返回是否已存在、已上传分片） |
| POST | `/api/media/chunk` | 上传分片（multipart，前端每片 5MB） |
| POST | `/api/media/merge` | 合并分片、校验 MD5 后写入 MinIO，生成缩略图 |
| GET / DELETE | `/api/media`、`/api/media/{id}` | 媒体列表、详情、删除（有引用时拒绝） |

### 内容管理（EDITOR、AUDITOR、ADMIN，写操作仅 EDITOR）

`/api/admin/items`、`/api/admin/inheritors`、`/api/admin/exhibitions` 三组接口结构一致：

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/`、`/{id}`、`/{id}/audit-logs` | EDITOR、AUDITOR、ADMIN | 列表（EDITOR 仅自己创建的）、详情、审核记录 |
| POST / PUT / DELETE | `/`、`/{id}` | EDITOR（且为创建者） | 新建、修改（需带 `version`）、删除草稿 |
| POST | `/{id}/submit` | EDITOR（且为创建者） | 提交审核（草稿 → 待审核） |
| POST | `/{id}/offline` | AUDITOR、ADMIN | 下架已发布内容（可填原因） |

### 审核与评论管理（AUDITOR、ADMIN）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/audits/pending` | 待审核任务（按类型、关键词、分页） |
| GET | `/api/admin/audits/logs` | 审核日志（按类型、动作、内容 ID、分页） |
| GET | `/api/admin/audits/{type}/{id}` | 审核详情（逐字段差异 + 审核历史） |
| POST | `/api/admin/audits/{type}/{id}/approve`、`/reject` | 通过、驳回（需带 `version`，驳回必填原因） |
| GET / POST / DELETE | `/api/admin/comments`、`/{id}/hide`、`/{id}/show`、`/{id}` | 评论管理：列表、隐藏（需原因）、恢复、删除 |

### 系统管理（仅 ADMIN）

| 路径 | 说明 |
|---|---|
| `/api/admin/users` | 用户列表（搜索 / 角色 / 状态 / 分页）、新建、改角色、启停、重置密码 |
| `/api/admin/categories` | 分类列表、新建、编辑、启停、删除（有内容时不允许删除） |
| `/api/admin/slots` | 时段列表（按日期范围）、新建、编辑、启停、删除（有预约时不允许）、批量生成 |
| `/api/admin/reservations` | 预约列表（日期 / 状态 / 关键词）、`/verify` 按预约码核销 |
| `/api/admin/stats` | `/overview`、`/audits`、`/reservations` 后台统计与趋势 |

---

## 实现要点

- **统一响应与异常**：`Result<T>` + `PageResult<T>`；业务异常由全局异常处理器转换为对应 HTTP 状态码与中文提示；参数校验失败返回字段级错误信息。
- **认证与鉴权**：无状态 JWT + 数据库用户；密码 BCrypt 存储；禁用账号、修改密码后旧 token 失效；三层权限控制（URL、方法、业务）。
- **审核版本与乐观锁**：内容实体带 `version` 乐观锁；修改与审核决策必须携带版本，冲突返回 `409` 并重拉最新数据；提交时保存版本快照，审核台按字段对比并渲染富文本预览。
- **分片上传**：浏览器端增量计算 MD5（自实现，无额外依赖）→ 检查秒传 / 已传分片 → 5MB 分片上传到后端临时目录 → 合并并校验 MD5 → 写入 MinIO、生成缩略图 → 清理临时分片；校验文件头签名防止伪造类型；定时任务清理过期分片与未被引用的媒体对象。
- **预约防超订**：名额判断与扣减在同一条 `UPDATE` 中完成；`(user_id, active_slot_id)` 唯一约束保证同一用户同一时段只有一个有效预约，取消后可重新预约；预约带版本号，防止重复取消或取消与核销并发冲突；支持按日期范围批量生成时段（可跳过闭馆日与已存在时段）。
- **富文本安全**：内容经 jsoup 白名单清洗后入库，前台仅渲染清洗后的 HTML；评论为纯文本展示。
- **前端体验**：Hand-written CSS Modules 设计系统（宣纸底色、朱红主色、金色辅色、宋体标题），无 UI 框架依赖；统一的 Modal / Confirm / Toast 组件；日期按后端无时区格式解析，避免时区偏移与 SSR 水合不一致；按角色控制菜单与操作按钮显隐。

---

## 常见问题

| 现象 | 排查 |
|---|---|
| 启动报数据库连接失败 | 确认 MySQL 已启动、`.env` 中 `DB_PASSWORD` 正确，且从 `backend/` 目录启动以读取 `../.env` |
| 上传媒体失败 / 图片打不开 | 确认 MinIO 容器运行（`docker ps`）及 `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD` 与 `.env` 一致；查看后端日志是否报连接 `localhost:9000` 失败 |
| 图片 / 视频返回 503 | MinIO 未启动或存储桶不可用，重启 `docker compose up -d` |
| 前端接口 401 自动跳登录 | token 过期、账号被禁用或已修改密码，重新登录即可 |
| 前端页面报 403 | 当前登录角色无权访问该后台页面，使用有权限的账号 |
| `next dev` 崩溃或缓存异常 | 停掉 dev 进程，删除 `frontend/.next` 后重新启动；不要同时运行 `next build` |
| 页面端口被占用 | 前端默认 `3000`，后端 `8080`，MinIO `9000/9001`，检查占用进程 |
| 中文乱码 | 数据库连接已指定 `characterEncoding=utf8&serverTimezone=Asia/Shanghai`，确认数据库与表为 `utf8mb4` |

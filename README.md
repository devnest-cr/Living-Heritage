# 非遗数字展馆（Heritage Museum）

非物质文化遗产数字展馆：展品、传承人、线上展览的录入、审核与发布，媒体分片上传，参观预约与核销，评论、收藏和统计。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Spring Boot 4.2 + Java 25 + Spring Data JPA + Spring Security + JWT |
| 数据库 | MySQL 8 |
| 对象存储 | MinIO（存放展品图片、音频、视频） |
| 前端 | Next.js（`frontend/`，pnpm） |

## 目录结构

```
implement/
├── .env                     敏感配置（docker compose 和后端共用，不提交）
├── docker-compose.yml       MinIO
├── backend/                 Spring Boot 后端
│   └── src/main/java/com/heritage/museum/
│       ├── common/          统一返回、分页、HTML 清洗、文件签名校验、密码规则
│       ├── config/          Security、MinIO、上传配置，管理员与分类初始化
│       ├── controller/      REST 接口（前台 /api/**，后台 /api/admin/**）
│       ├── dto/             请求与视图对象
│       ├── entity/          JPA 实体与枚举
│       ├── exception/       业务异常与全局异常处理
│       ├── repository/      数据访问
│       ├── security/        JWT 生成、校验与过滤器
│       └── service/         业务逻辑（审核、媒体、预约、统计等）
└── frontend/                Next.js 前端
```

## 角色

| 角色 | 说明 |
|---|---|
| USER | 注册用户：收藏、评论、预约参观 |
| EDITOR | 内容编辑：录入展品/传承人/展览，上传媒体，提交审核 |
| AUDITOR | 审核员：审核通过/驳回，下架内容，管理评论 |
| ADMIN | 系统管理员：用户与角色、分类字典、预约时段、预约核销、统计；也可审核、下架 |

未登录访客可以浏览已发布的内容、分类、开放时段、公开统计和评论。

## 内容审核流程

展品、传承人、展览三类内容共用同一套状态：

```
DRAFT 草稿 ──提交──> PENDING 待审核 ──通过──> PUBLISHED 已发布 ──下架──> OFFLINE 已下架
   ^                    │                                                │
   │                    └──驳回──> REJECTED 已驳回 ──────────────────────┤
   └──────────────────── 修改后回到草稿 <─────────────────────────────────┘
```

- 编辑提交时保存版本快照，审核台按快照对比字段差异。
- 每次流转都会写审核日志，可在 `/api/admin/{items|inheritors|exhibitions}/{id}/audit-logs` 查看。
- PUBLISHED → PENDING 为预留流转：目前已发布内容需先下架再修改。

## 运行

### 1. 准备 `.env`

在 `implement/` 下创建 `.env`（KEY=VALUE 格式），后端启动时通过 `spring.config.import` 从上一级目录读取：

| 变量 | 必填 | 说明 |
|---|---|---|
| `MINIO_ROOT_USER` | 是 | MinIO 账号，docker compose 与后端共用 |
| `MINIO_ROOT_PASSWORD` | 是 | MinIO 密码 |
| `DB_PASSWORD` | 是 | MySQL 密码 |
| `APP_JWT_SECRET` | 是 | JWT 签名密钥 |
| `DB_USERNAME` | 否 | MySQL 用户名，默认 `root` |
| `MINIO_ENDPOINT` | 否 | 默认 `http://localhost:9000` |
| `APP_ADMIN_INITIAL_PWD` | 否 | 管理员 `admin` 的初始密码；不设则随机生成并打印到日志 |
| `APP_CHUNK_DIR` | 否 | 分片上传临时目录，默认 `./data/chunks` |

### 2. 启动 MinIO

```bash
cd implement
docker compose up -d
```

API 端口 9000（后端连接用），控制台 http://localhost:9001 。存储桶 `heritage-media`。

### 3. 启动后端

MySQL 8 需已启动，数据库 `heritage_museum` 会自动创建（`createDatabaseIfNotExist=true`），表结构由 JPA `ddl-auto: update` 生成。

```bash
cd implement/backend   # 必须从 backend 目录启动，才能读到 ../.env
./mvnw spring-boot:run      # Windows cmd / PowerShell 下用 mvnw.cmd spring-boot:run
```

服务地址 http://localhost:8080 。首次启动会创建管理员 `admin` 和默认分类。

### 4. 启动前端

```bash
cd implement/frontend
pnpm install
pnpm dev
```

访问 http://localhost:3000 （后端 CORS 默认只允许该地址）。

## 接口概览

统一返回 `Result` 结构，分页接口返回 `PageResult`。需要登录的接口在请求头携带 `Authorization: Bearer <token>`。

### 公开（无需登录）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login`、`/api/auth/register` | 登录、注册 |
| GET | `/api/items`、`/api/items/{id}` | 已发布展品 |
| GET | `/api/inheritors`、`/api/inheritors/{id}` | 已发布传承人 |
| GET | `/api/exhibitions`、`/api/exhibitions/{id}` | 已发布展览 |
| GET | `/api/categories` | 分类 |
| GET | `/api/slots`、`/api/slots/{id}` | 开放预约的时段 |
| GET | `/api/comments` | 评论列表 |
| GET | `/api/stats/public/overview`、`/ranking`、`/distribution` | 公开统计 |
| GET | `/api/media/{id}/stream`、`/api/media/{id}/thumbnail` | 媒体播放与缩略图（供 `<img>`/`<video>` 直接加载） |

### 登录用户

| 方法 | 路径 | 说明 |
|---|---|---|
| GET / PUT | `/api/auth/me`、`/api/auth/password` | 当前用户、修改密码 |
| POST / GET / DELETE | `/api/comments`、`/api/comments/mine`、`/api/comments/{id}` | 发表、我的评论、删除 |
| POST / DELETE / GET | `/api/favorites`、`/api/favorites/{type}/{targetId}`、`/status`、`/mine` | 收藏 |
| POST / GET | `/api/reservations`、`/mine`、`/{id}`、`/{id}/cancel` | 预约参观 |

### 媒体上传（EDITOR、ADMIN）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/media/check` | 秒传 / 断点续传检查 |
| POST | `/api/media/chunk` | 上传分片（multipart，每片 5MB） |
| POST | `/api/media/merge` | 合并分片、校验 MD5 后写入 MinIO |
| GET / DELETE | `/api/media`、`/api/media/{id}` | 媒体列表、详情、删除 |

### 内容管理（EDITOR、AUDITOR、ADMIN）

`/api/admin/items`、`/api/admin/inheritors`、`/api/admin/exhibitions` 三组接口结构相同：

| 方法 | 路径 | 权限 |
|---|---|---|
| GET | `/`、`/{id}`、`/{id}/audit-logs` | EDITOR、AUDITOR、ADMIN |
| POST / PUT / DELETE | `/`、`/{id}` | EDITOR |
| POST | `/{id}/submit` | EDITOR |
| POST | `/{id}/offline` | AUDITOR、ADMIN |

### 审核台（AUDITOR、ADMIN）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/audits/pending` | 待审核任务 |
| GET | `/api/admin/audits/logs` | 审核日志 |
| GET | `/api/admin/audits/{type}/{id}` | 审核详情（含版本差异） |
| POST | `/api/admin/audits/{type}/{id}/approve`、`/reject` | 通过、驳回 |
| GET / POST / DELETE | `/api/admin/comments`、`/{id}/hide`、`/{id}/show`、`/{id}` | 评论管理 |

### 系统管理（ADMIN）

| 路径 | 说明 |
|---|---|
| `/api/admin/users` | 用户列表、新建、改角色、启停、重置密码 |
| `/api/admin/categories` | 分类字典增删改、启停 |
| `/api/admin/slots` | 预约时段增删改、批量生成 |
| `/api/admin/reservations` | 预约列表、`/verify` 核销 |
| `/api/admin/stats` | `/overview`、`/audits`、`/reservations` 后台统计 |

## 实现要点

- **审核版本**：内容实体带乐观锁版本号，并发修改返回冲突；提交审核时保存快照用于差异对比。
- **分片上传**：分片先写本地临时目录，合并后校验 MD5 并写入 MinIO，再删除临时分片；校验文件头签名防止伪造类型；图片生成缩略图；定时任务清理过期分片和未引用的媒体。
- **预约防超订**：名额判断和扣减在同一条 UPDATE 中完成；`(user_id, active_slot_id)` 唯一约束保证同一用户同一时段只有一个有效预约，取消后可重新预约；预约记录带版本号，防止重复取消或取消与核销同时发生。
- **安全**：URL 级规则在 `SecurityConfig`，方法级 `@PreAuthorize` 进一步细分；富文本经 HTML 清洗后保存。

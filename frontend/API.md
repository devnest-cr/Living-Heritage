# 非遗数字博物馆 · 前端接口文档

> 根据后端源码（controller / dto / SecurityConfig / GlobalExceptionHandler）整理，更新于 2026-12-16。如有出入，以后端代码为准。

## 目录

1. 通用约定
2. 枚举
3. 认证
4. 前台公开接口
5. 个人功能（需登录）
6. 内容后台
7. 媒体上传与媒体库
8. 审核台
9. 评论管理
10. 系统管理
11. 数据类型定义（TypeScript）

---

## 1. 通用约定

### 1.1 地址与跨域

- 后端默认端口 `8080`，所有接口都以 `/api` 开头。
- 后端 CORS 只放行 `http://localhost:3000`（配置项 `app.cors.allowed-origins`）。前端开发服务器用别的端口时，要么改这项配置，要么在 dev server 里把 `/api` 代理到 `http://localhost:8080`（推荐，这样媒体地址也能直接用）。
- 除分片上传（`multipart/form-data`）外，请求体都是 JSON。

### 1.2 统一返回格式

```json
{ "code": 0, "message": "success", "data": {} }
```

- `code = 0` 表示成功。失败时 `code` 与 HTTP 状态码相同，`data` 为 `null`，`message` 是可以直接展示给用户的中文提示。
- 没有返回数据的接口（删除等），`data` 为 `null`。
- 例外：`GET /api/media/{id}/stream` 和 `GET /api/media/{id}/thumbnail` 直接返回文件内容，不包装。

### 1.3 错误码

| code | 含义 / 常见场景 | 前端建议 |
|---|---|---|
| 400 | 参数校验失败（多条提示用「；」连接）、参数格式错误、缺少参数、请求体不是合法 JSON、业务规则不满足（如提交审核时必填项未填） | 直接提示 message |
| 401 | 未登录、Token 过期或已失效；登录接口中表示用户名或密码错误 | 清除 Token，跳转登录页（登录页本身除外） |
| 403 | 角色无权访问；编辑操作别人创建的内容 | 提示无权限 |
| 404 | 资源不存在、接口不存在 | 显示 404 页或提示 |
| 405 | 请求方法不对 | — |
| 409 | 当前状态不允许该操作（如「当前状态为「草稿」，不能变为「已下架」」）、version 不一致（他人已修改）、重复数据（重复用户名、重复预约等） | 提示 message，并刷新当前数据 |
| 413 | 上传内容过大 | 提示改用分片上传 |
| 415 | Content-Type 不支持 | — |
| 500 | 服务器内部错误 | 通用错误提示 |
| 503 | 文件存储服务（MinIO）不可用 | 提示稍后重试 |

建议的 axios 响应拦截器：HTTP 2xx 且 `code === 0` 时返回 `data`；否则按上表处理并 reject。

### 1.4 认证与 Token

- 登录 / 注册成功后返回 `token`，之后请求头带 `Authorization: Bearer <token>`。
- `expiresIn` 是有效秒数（默认 86400，即 24 小时）。没有刷新 Token 的接口，过期后重新登录。
- 退出登录由前端丢弃 Token 完成，没有服务端接口。
- 以下情况旧 Token **立即失效**（下一次请求返回 401）：账号被禁用、被修改角色、被管理员重置密码、自己修改密码。自己修改密码的接口会返回新 Token，直接替换即可。
- 角色以数据库为准。管理员改了角色后，该用户需要重新登录拿新 Token。
- 公开接口不带 Token 或 Token 无效都能访问；需要登录的接口没有有效 Token 时返回 401。
- 媒体文件地址公开，`<img>`、`<video>`、`<audio>` 不需要带 Token。

### 1.5 角色与权限

| 角色 | 值 | 能做什么 |
|---|---|---|
| 游客 | （未登录） | 浏览已发布内容、评论列表、预约时段、公开统计 |
| 注册用户 | `USER` | 收藏、评论、预约参观（公开注册的账号就是这个角色） |
| 内容编辑 | `EDITOR` | 新建 / 修改 / 删除 / 提交审核展品、传承人、展览（只能操作自己创建的）；上传媒体、使用媒体库 |
| 审核员 | `AUDITOR` | 审核台（通过 / 驳回）、下架内容、评论管理；可查看内容后台的全部内容 |
| 系统管理员 | `ADMIN` | 用户与角色、分类字典、预约时段、预约核销、数据看板；另外拥有审核员的全部权限和媒体库权限 |

- 所有已登录的角色都可以使用收藏、评论、预约等个人功能。
- 新建、修改、提交、删除内容**只允许 `EDITOR`**，`ADMIN` 也不行。

### 1.6 分页

- 请求参数：`page` 从 **1** 开始；`size` 范围 1–100，超出会被自动截断。各接口的默认 size 见具体说明。
- 返回结构 `PageResult<T>`：

```json
{ "records": [], "total": 35, "page": 1, "size": 10 }
```

### 1.7 数据格式

| 类型 | 格式 | 示例 |
|---|---|---|
| 日期 | `yyyy-MM-dd` | `2026-12-16` |
| 时间 | `HH:mm:ss`（请求里传 `HH:mm` 也可以） | `09:00:00` |
| 日期时间 | ISO-8601，无时区后缀，为服务器时间（Asia/Shanghai），可能带小数秒 | `2026-12-16T14:30:00` |
| 枚举 | 请求和返回都用英文值；返回里通常同时带 `xxxLabel` 中文名，可直接展示 | `"status": "PENDING", "statusLabel": "待审核"` |

### 1.8 version（并发修改检查）

后台修改展品、传承人、展览时，以及审核通过 / 驳回时，都要带上**读取时拿到的 `version`**。如果期间内容被别人改过，会返回 409（如「数据已被他人修改，请刷新后重试」），前端应重新拉取详情。

### 1.9 富文本与纯文本

- 展品详情、传承人生平、展览正文的 `content` 是富文本 HTML，后端保存前会做安全过滤，可以用 `v-html` / `dangerouslySetInnerHTML` 渲染。
- 评论的 `content` 是**纯文本**，请按文本渲染（不要用 `v-html`），换行可以用 CSS `white-space: pre-wrap`。

---

## 2. 枚举

| 枚举 | 值 |
|---|---|
| ContentType 内容类型 | `ITEM` 展品、`INHERITOR` 传承人、`EXHIBITION` 展览 |
| ContentStatus 内容状态 | `DRAFT` 草稿、`PENDING` 待审核、`PUBLISHED` 已发布、`REJECTED` 已驳回、`OFFLINE` 已下架 |
| HeritageLevel 保护级别 | `NATIONAL` 国家级、`PROVINCIAL` 省级、`MUNICIPAL` 市级、`COUNTY` 县级 |
| Role 角色 | `USER` 注册用户、`EDITOR` 内容编辑、`AUDITOR` 审核员、`ADMIN` 系统管理员 |
| CommentStatus 评论状态 | `VISIBLE` 显示中、`HIDDEN` 已隐藏 |
| ReservationStatus 预约状态 | `BOOKED` 已预约、`CANCELLED` 已取消、`VERIFIED` 已核销 |
| AuditAction 审核操作 | `SUBMIT` 提交审核、`APPROVE` 审核通过、`REJECT` 审核驳回、`OFFLINE` 下架 |
| MediaKind 媒体类型 | `IMAGE` 图片、`VIDEO` 视频、`AUDIO` 音频 |
| DayOfWeek 星期 | `MONDAY` … `SUNDAY`（批量生成时段时的闭馆日） |

### 2.1 内容状态流转

- `DRAFT → PENDING`：编辑提交审核
- `PENDING → PUBLISHED` / `PENDING → REJECTED`：审核通过 / 驳回
- `PUBLISHED → OFFLINE`：审核员或管理员下架
- `REJECTED → DRAFT`、`OFFLINE → DRAFT`：回到草稿，修改后再次提交

已发布的内容要先下架才能修改。不合法的流转返回 409。前台只能看到 `PUBLISHED` 的内容。

### 2.2 媒体类型

| 类型 | 支持的扩展名 | 单文件上限 |
|---|---|---|
| IMAGE | jpg、jpeg、png、gif、webp | 20 MB |
| VIDEO | mp4、webm | 2 GB |
| AUDIO | mp3、m4a、ogg、wav | 200 MB |

---

## 3. 认证 `/api/auth`

| 方法 | 路径 | 权限 | 请求体 | 返回 data |
|---|---|---|---|---|
| POST | `/api/auth/login` | 公开 | `LoginRequest` | `LoginResponse` |
| POST | `/api/auth/register` | 公开 | `RegisterRequest` | `LoginResponse`（注册后直接登录） |
| GET | `/api/auth/me` | 登录 | — | `UserInfo` |
| PUT | `/api/auth/password` | 登录 | `ChangePasswordRequest` | `LoginResponse`（新 Token） |

字段规则：

- `username`：注册时为 4–32 位字母、数字或下划线。
- `password` / `newPassword`：8–64 位，至少包含一个字母和一个数字，只能是可见 ASCII 字符（不能含空格或中文）。
- `nickname`：可选，最多 32 个字符。

```jsonc
// POST /api/auth/login
{ "username": "admin", "password": "Abc12345" }

// 返回的 data
{
  "token": "eyJhbGciOi...",
  "expiresIn": 86400,
  "user": { "id": 1, "username": "admin", "nickname": "管理员", "role": "ADMIN", "roleLabel": "系统管理员", "enabled": true }
}
```

页面启动时可以调 `GET /api/auth/me` 校验本地 Token，并拿到最新角色。

---

## 4. 前台公开接口（无需登录，只返回已发布内容）

### 4.1 分类

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/categories` | 启用的分类 `CategoryView[]` |

### 4.2 展品

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/items` | `PageResult<ItemCardView>` |
| GET | `/api/items/{id}` | `ItemDetailView`（浏览量 +1） |

列表参数：

| 参数 | 说明 |
|---|---|
| `category` | 分类 id |
| `level` | 保护级别 |
| `region` | 地区，如 `浙江省` |
| `keyword` | 关键字模糊搜索 |
| `sort` | `latest` 最新（默认） / `popular` 最热 |
| `page` / `size` | 默认 1 / 12 |

### 4.3 传承人

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/inheritors` | `PageResult<InheritorCardView>` |
| GET | `/api/inheritors/{id}` | `InheritorDetailView`（`items` 只包含已发布的关联展品；浏览量 +1） |

列表参数：`level`、`region`、`itemId`（只看某个展品的传承人，用于展品详情页的「相关传承人」）、`keyword`、`sort`（`latest` / `popular`）、`page` / `size`（默认 1 / 12）。

### 4.4 专题展览

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/exhibitions` | `PageResult<ExhibitionCardView>` |
| GET | `/api/exhibitions/{id}` | `ExhibitionDetailView`（浏览量 +1） |

列表参数：`keyword`、`sort`（`latest` / `popular`）、`page` / `size`（默认 1 / 12）。

详情里的 `items` 是按展出顺序排列的展品（`ExhibitionStopView`）。已下架的展品不展示，`no` 从 1 开始连续编号，`note` 是该展品在本展览中的解说。

### 4.5 评论列表

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/comments?type=ITEM&targetId=1&page=1&size=10` | `PageResult<CommentView>` |

`type` 和 `targetId` 必填。`CommentView.userId` 等于当前登录用户 id 时显示「删除」按钮。

### 4.6 预约时段

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/slots?from=2026-12-16&to=2026-12-29` | `SlotView[]`（不分页） |
| GET | `/api/slots/{id}` | `SlotView` |

- `from` / `to` 可选，默认从今天起 14 天，最多 31 天。
- `bookable` 为 true 表示开放预约、还有名额且时段尚未开始；为 false 时置灰。

### 4.7 公开统计

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/stats/public/overview` | `PublicOverviewView`：已发布的展品、传承人、展览数量和总浏览量（首页数字） |
| GET | `/api/stats/public/ranking?type=&limit=10` | `RankingView[]`：浏览量排行。`type` 不传则三类合并；`limit` 1–50，默认 10 |
| GET | `/api/stats/public/distribution` | `DistributionView`：已发布展品按分类、保护级别、地区的分布（地区只取数量最多的若干个） |

---

## 5. 个人功能（需登录，任何角色）

### 5.1 收藏

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| POST | `/api/favorites` | `{ "type": "ITEM", "targetId": 1 }` | `FavoriteStatusView` |
| DELETE | `/api/favorites/{type}/{targetId}`，如 `/api/favorites/ITEM/1` | — | `FavoriteStatusView` |
| GET | `/api/favorites/status?type=ITEM&targetId=1` | — | `FavoriteStatusView` |
| GET | `/api/favorites/mine?type=&page=1&size=12` | `type` 可选 | `PageResult<FavoriteView>` |

- `FavoriteStatusView` 为 `{ favorited, count }`。收藏或取消收藏后，直接用返回值刷新按钮状态和数量。
- `status` 接口需要登录，未登录时不要调用（按「未收藏」显示）。
- `FavoriteView.available` 为 false 表示内容已下架或已删除，列表中置灰、不可点击。

### 5.2 评论

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| POST | `/api/comments` | `{ "type": "ITEM", "targetId": 1, "content": "..." }`，content 必填，最多 500 字 | `CommentView` |
| GET | `/api/comments/mine?page=1&size=10` | — | `PageResult<MyCommentView>`（包含被隐藏的评论及隐藏原因） |
| DELETE | `/api/comments/{id}` | 只能删除自己的评论 | `null` |

### 5.3 参观预约

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| POST | `/api/reservations` | `ReservationRequest` | `ReservationView` |
| GET | `/api/reservations/mine?status=&page=1&size=10` | `status` 可选 | `PageResult<ReservationView>` |
| GET | `/api/reservations/{id}` | — | `ReservationView` |
| POST | `/api/reservations/{id}/cancel` | — | `ReservationView` |

```json
{ "slotId": 1, "visitors": 2, "contactName": "张三", "contactPhone": "13800000000" }
```

- `visitors` 为 1–5；`contactName` 必填，最多 20 个字符；`contactPhone` 为 1 开头的 11 位手机号。
- 返回的 `code` 是预约码，入馆时出示（可以生成二维码），由管理员核销。
- `cancellable` 为 true（已预约且时段未开始）时才显示「取消」；`expired` 为 true 表示时段已结束但没有到场核销。
- 名额不足、时段不可预约、重复预约同一时段等情况会返回 400 或 409，并带提示。

---

## 6. 内容后台（`EDITOR` / `AUDITOR` / `ADMIN`）

展品、传承人、展览三类接口结构相同：

| 方法 | 路径（以展品为例） | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/admin/items` | 三个角色 | 分页列表，编辑只能看到自己创建的 |
| GET | `/api/admin/items/{id}` | 三个角色 | 详情（编辑页回显） |
| GET | `/api/admin/items/{id}/audit-logs` | 三个角色 | 审核记录 `AuditLogView[]`，最新的在前（可用来显示驳回原因） |
| POST | `/api/admin/items` | EDITOR | 新建，保存为草稿 |
| PUT | `/api/admin/items/{id}` | EDITOR | 修改，**必须带 version** |
| POST | `/api/admin/items/{id}/submit` | EDITOR | 提交审核 |
| POST | `/api/admin/items/{id}/offline` | AUDITOR / ADMIN | 下架，请求体可选：`{ "reason": "..." }`（最多 200 字） |
| DELETE | `/api/admin/items/{id}` | EDITOR | 删除 |

传承人把路径中的 `items` 换成 `inheritors`，展览换成 `exhibitions`。新建、修改、提交、下架都返回最新的详情对象。

- 保存时只校验名称必填，其余必填项在**提交审核时**统一校验，不满足时返回 400 和具体提示。
- 编辑只能操作自己创建的内容，否则返回 403。
- 已发布的内容要先下架才能修改；当前状态不允许的操作返回 409（message 会说明当前状态）。

### 6.1 展品 `/api/admin/items`

列表参数：`keyword`、`status`、`category`（分类 id）、`page` / `size`（默认 1 / 10）。列表返回 `PageResult<AdminItemView>`，详情返回 `AdminItemDetail`。

请求体 `ItemRequest`：

| 字段 | 说明 |
|---|---|
| `name` | 必填，最多 100 个字符 |
| `categoryId` | 分类 id |
| `level` | 保护级别 |
| `region` | 地区，最多 32 个字符 |
| `summary` | 简介，最多 500 个字符 |
| `content` | 详情，富文本 HTML |
| `version` | 修改时必填 |

### 6.2 传承人 `/api/admin/inheritors`

列表参数：`keyword`、`status`、`level`、`page` / `size`（默认 1 / 10）。列表返回 `PageResult<AdminInheritorView>`，详情返回 `AdminInheritorDetail`。详情中的 `items` 是全部关联展品（不论状态，带 `status`），方便编辑发现已下架的展品。

请求体 `InheritorRequest`：

| 字段 | 说明 |
|---|---|
| `name` | 必填，最多 50 个字符 |
| `level` | 保护级别 |
| `region` | 地区，最多 32 个字符 |
| `birthYear` | 出生年份，1850–2100 |
| `summary` | 简介，最多 500 个字符 |
| `content` | 生平，富文本 HTML |
| `itemIds` | 关联展品 id 的**完整列表**（覆盖式保存），最多 50 个；新加入的展品必须已发布 |
| `version` | 修改时必填 |

### 6.3 专题展览 `/api/admin/exhibitions`

列表参数：`keyword`、`status`、`page` / `size`（默认 1 / 10）。列表返回 `PageResult<AdminExhibitionView>`，详情返回 `AdminExhibitionDetail`。详情中的 `items` 是完整的展品编排（不论展品状态，带 `status`）。

请求体 `ExhibitionRequest`：

| 字段 | 说明 |
|---|---|
| `name` | 必填，最多 100 个字符 |
| `subtitle` | 副标题，最多 100 个字符 |
| `summary` | 简介，最多 500 个字符 |
| `content` | 正文，富文本 HTML |
| `startDate` / `endDate` | 展期 |
| `items` | 展品编排的**完整列表**（覆盖式保存），最多 100 件；数组顺序就是展出顺序；新加入的展品必须已发布 |
| `items[].itemId` | 必填 |
| `items[].note` | 本展览中的解说，最多 500 个字符 |
| `version` | 修改时必填 |

```json
{
  "name": "指尖上的江南",
  "subtitle": "传统手工艺专题展",
  "startDate": "2026-12-20",
  "endDate": "2027-03-01",
  "items": [ { "itemId": 3, "note": "开篇展品" }, { "itemId": 1, "note": null } ],
  "version": 2
}
```

---

## 7. 媒体上传与媒体库 `/api/media`

权限：上传和媒体库为 `EDITOR` / `ADMIN`；`stream` / `thumbnail` 公开。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/media/check?md5=&filename=&size=` | 秒传检测，并返回已上传的分片 → `MediaCheckView` |
| POST | `/api/media/chunk` | multipart 表单：`md5`、`index`（从 0 开始）、`file`（分片） → `null` |
| POST | `/api/media/merge` | `{ "md5": "...", "filename": "a.mp4", "size": 123456 }` → `MediaView` |
| GET | `/api/media?kind=IMAGE&keyword=&page=1&size=20` | 媒体库 → `PageResult<MediaView>` |
| GET | `/api/media/{id}` | `MediaView` |
| DELETE | `/api/media/{id}` | 只能删除没有被任何内容引用的文件（`refCount` 为 0） |
| GET | `/api/media/{id}/stream` | 公开，原文件，支持 Range（视频可拖动进度） |
| GET | `/api/media/{id}/thumbnail` | 公开，图片缩略图；没有生成缩略图时返回原图 |

上传流程：

1. 前端计算整个文件的 MD5（32 位十六进制，可以用 spark-md5 分块计算）。
2. 调 `GET /api/media/check`：
   - `exists` 为 true：文件已存在，直接使用返回的 `media`（秒传）。
   - 否则按返回的 `chunkSize`（目前为 5 MB）切片，共 `totalChunks` 片，**跳过 `uploadedChunks` 里已有的序号**（断点续传）。
3. 逐片调 `POST /api/media/chunk`（FormData：`md5`、`index`、`file`）。
4. 全部上传完后调 `POST /api/media/merge`，返回 `MediaView`。

注意：

- 文件类型按扩展名判断（见 2.2），不支持的扩展名或超过大小上限时会返回错误提示。
- 单个请求最大 12 MB，大文件不要整体上传。
- `merge` 中 `md5` 必须是 32 位十六进制，`filename` 最多 255 个字符，`size` 为文件总字节数。分片数由服务端按 `size` 计算。
- `url` / `thumbnailUrl` 是相对路径（如 `/api/media/12/stream`）。前端走代理时可以直接用，否则要拼上后端地址。在富文本中插入图片、视频、音频时使用这个地址。`thumbnailUrl` 只有图片才有。

---

## 8. 审核台 `/api/admin/audits`（`AUDITOR` / `ADMIN`）

路径中的 `{type}` 取 `ITEM` / `INHERITOR` / `EXHIBITION`。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/audits/pending?type=ITEM&keyword=&page=1&size=10` | 待审核列表，`type` 默认 `ITEM`，先提交的排在前面 → `PageResult<AuditTaskView>` |
| GET | `/api/admin/audits/logs?type=&contentId=&action=&page=1&size=20` | 审核日志 → `PageResult<AuditLogView>` |
| GET | `/api/admin/audits/{type}/{id}` | 审核详情：与上次审核通过时的逐字段对比 + 审核记录 → `AuditDetailView` |
| POST | `/api/admin/audits/{type}/{id}/approve` | `{ "version": 3, "reason": "可选" }` → `AuditDetailView` |
| POST | `/api/admin/audits/{type}/{id}/reject` | `{ "version": 3, "reason": "必填" }` → `AuditDetailView` |

- `version` 用详情接口返回的值。审核员打开详情后内容又被修改的，返回 409，避免审核的不是看到的那一版。
- `reason` 最多 200 个字符，驳回时必填。
- `AuditTaskView.republish` 为 true 表示这条内容以前发布过（下架或驳回后重新提交），可以加一个「重新提交」标签。
- `AuditDetailView.lastSnapshotNo` 为 null 表示首次审核，此时 `fields` 中的 `before` 都是 null、`changed` 都是 false；否则高亮 `changed` 为 true 的行。
- 下架不在审核台，用第 6 节各内容的 `offline` 接口。

---

## 9. 评论管理 `/api/admin/comments`（`AUDITOR` / `ADMIN`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/comments?type=&targetId=&status=&keyword=&page=1&size=20` | `PageResult<AdminCommentView>` |
| POST | `/api/admin/comments/{id}/hide` | 隐藏，请求体可选：`{ "reason": "..." }`（最多 200 字） → `AdminCommentView` |
| POST | `/api/admin/comments/{id}/show` | 恢复显示 → `AdminCommentView` |
| DELETE | `/api/admin/comments/{id}` | 删除 |

---

## 10. 系统管理（`ADMIN`）

### 10.1 用户 `/api/admin/users`

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| GET | `/api/admin/users?keyword=&role=&enabled=&page=1&size=10` | — | `PageResult<AdminUserView>` |
| GET | `/api/admin/users/{id}` | — | `AdminUserView` |
| POST | `/api/admin/users` | `CreateUserRequest` | `AdminUserView` |
| PUT | `/api/admin/users/{id}/role` | `{ "role": "EDITOR" }` | `AdminUserView` |
| PUT | `/api/admin/users/{id}/status` | `{ "enabled": false }` | `AdminUserView` |
| PUT | `/api/admin/users/{id}/password` | `{ "newPassword": "..." }` | `null` |

- `CreateUserRequest`：`username`、`password` 规则同注册；`nickname` 可选；`role` 必填。用于直接创建编辑、审核员等账号。
- 修改角色、禁用、重置密码后，该用户已登录的 Token 立即失效。

### 10.2 分类字典 `/api/admin/categories`

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| GET | `/api/admin/categories` | — | 全部分类（含已停用） `AdminCategoryView[]` |
| POST | `/api/admin/categories` | `CategoryRequest` | `AdminCategoryView` |
| PUT | `/api/admin/categories/{id}` | `CategoryRequest` | `AdminCategoryView` |
| PUT | `/api/admin/categories/{id}/status` | `{ "enabled": false }` | `AdminCategoryView` |
| DELETE | `/api/admin/categories/{id}` | — | `null` |

`CategoryRequest`：`name` 必填，最多 32 个字符；`description` 最多 200 个字符；`sortOrder` 为 0–9999，不填为 0。

### 10.3 预约时段 `/api/admin/slots`

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| GET | `/api/admin/slots?from=&to=&page=1&size=20` | 默认从今天起 31 天 | `PageResult<AdminSlotView>` |
| POST | `/api/admin/slots` | `SlotRequest` | `AdminSlotView` |
| POST | `/api/admin/slots/batch` | `SlotBatchRequest` | `SlotBatchResult` |
| PUT | `/api/admin/slots/{id}` | `SlotRequest` | `AdminSlotView` |
| DELETE | `/api/admin/slots/{id}` | — | `null` |

- `SlotRequest`：`visitDate`、`startTime`、`endTime`、`capacity`（1–1000）必填；`enabled` 不填时按开放处理；`note` 最多 100 个字符。
- 批量生成：在 `[fromDate, toDate]` 的每一天（跳过 `closedDays`）按 `times` 生成时段；与已有时段重叠或已过时间的会跳过。`times` 为 1–10 个时间段。返回 `{ created, skipped }`。

```json
{
  "fromDate": "2026-12-21",
  "toDate": "2027-01-17",
  "capacity": 100,
  "closedDays": ["MONDAY"],
  "times": [
    { "startTime": "09:00", "endTime": "11:30" },
    { "startTime": "13:30", "endTime": "16:30" }
  ],
  "note": ""
}
```

### 10.4 预约管理与入馆核销 `/api/admin/reservations`

| 方法 | 路径 | 请求 | 返回 data |
|---|---|---|---|
| GET | `/api/admin/reservations?date=2026-12-16&slotId=&status=&keyword=&page=1&size=20` | — | `PageResult<AdminReservationView>` |
| POST | `/api/admin/reservations/verify` | `{ "code": "ABCD2345" }` | `AdminReservationView` |

预约码不区分大小写，可以带空格或连字符（手输、扫码都可以），最多 16 个字符。

### 10.5 数据看板 `/api/admin/stats`

| 方法 | 路径 | 返回 data |
|---|---|---|
| GET | `/api/admin/stats/overview` | `AdminOverviewView` |
| GET | `/api/admin/stats/audits?from=&to=` | `AuditStatsView`，默认最近 30 天 |
| GET | `/api/admin/stats/reservations?from=&to=` | `ReservationTrendView`，按参观日统计，默认今天往前 22 天到往后 7 天 |

日期区间两端都包含，最长 366 天。`daily` 里区间内每天都有一行（没有数据时为 0），可以直接画折线图。

---

## 11. 数据类型定义（TypeScript）

```ts
type ContentType = 'ITEM' | 'INHERITOR' | 'EXHIBITION'
type ContentStatus = 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'OFFLINE'
type HeritageLevel = 'NATIONAL' | 'PROVINCIAL' | 'MUNICIPAL' | 'COUNTY'
type Role = 'USER' | 'EDITOR' | 'AUDITOR' | 'ADMIN'
type CommentStatus = 'VISIBLE' | 'HIDDEN'
type ReservationStatus = 'BOOKED' | 'CANCELLED' | 'VERIFIED'
type AuditAction = 'SUBMIT' | 'APPROVE' | 'REJECT' | 'OFFLINE'
type MediaKind = 'IMAGE' | 'VIDEO' | 'AUDIO'
type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY'

/** yyyy-MM-dd */
type LocalDate = string
/** HH:mm:ss */
type LocalTime = string
/** yyyy-MM-ddTHH:mm:ss */
type LocalDateTime = string

interface Result<T> { code: number; message: string; data: T | null }
interface PageResult<T> { records: T[]; total: number; page: number; size: number }
/** 统计通用项：key 为枚举名或 id，label 直接展示 */
interface NamedCount { key: string; label: string; count: number }

// ---------- 认证 ----------
interface LoginRequest { username: string; password: string }
interface RegisterRequest { username: string; password: string; nickname?: string }
interface ChangePasswordRequest { oldPassword: string; newPassword: string }
interface UserInfo { id: number; username: string; nickname: string; role: Role; roleLabel: string; enabled: boolean }
interface LoginResponse { token: string; expiresIn: number; user: UserInfo }

// ---------- 前台 ----------
interface CategoryView { id: number; name: string; description: string | null; sortOrder: number }
interface ItemCardView {
  id: number; name: string; categoryId: number | null; categoryName: string | null
  level: HeritageLevel | null; levelLabel: string | null; region: string | null; summary: string | null
  viewCount: number; publishedAt: LocalDateTime | null
}
interface ItemDetailView extends ItemCardView { content: string | null }
interface InheritorCardView {
  id: number; name: string; level: HeritageLevel | null; levelLabel: string | null; region: string | null
  birthYear: number | null; summary: string | null; viewCount: number; publishedAt: LocalDateTime | null
}
interface InheritorDetailView extends InheritorCardView { content: string | null; items: ItemCardView[] }
interface ExhibitionCardView {
  id: number; name: string; subtitle: string | null; summary: string | null
  startDate: LocalDate | null; endDate: LocalDate | null; viewCount: number; publishedAt: LocalDateTime | null
}
interface ExhibitionStopView { no: number; note: string | null; item: ItemCardView }
interface ExhibitionDetailView extends ExhibitionCardView { content: string | null; items: ExhibitionStopView[] }
interface CommentView { id: number; userId: number; nickname: string; content: string; createdAt: LocalDateTime }
interface SlotView {
  id: number; visitDate: LocalDate; startTime: LocalTime; endTime: LocalTime
  capacity: number; remaining: number; bookable: boolean; note: string | null
}
interface PublicOverviewView { items: number; inheritors: number; exhibitions: number; totalViews: number }
interface RankingView { type: ContentType; typeLabel: string; id: number; name: string; viewCount: number }
interface DistributionView { byCategory: NamedCount[]; byLevel: NamedCount[]; byRegion: NamedCount[] }

// ---------- 个人功能 ----------
interface FavoriteRequest { type: ContentType; targetId: number }
interface FavoriteStatusView { favorited: boolean; count: number }
interface FavoriteView {
  id: number; type: ContentType; typeLabel: string; targetId: number
  name: string            // 内容已删除时为「（内容已删除）」
  available: boolean      // false：已下架或已删除，置灰
  createdAt: LocalDateTime
}
interface CommentRequest { type: ContentType; targetId: number; content: string }
interface MyCommentView {
  id: number; type: ContentType; typeLabel: string; targetId: number; targetName: string
  content: string; status: CommentStatus; statusLabel: string; hiddenReason: string | null; createdAt: LocalDateTime
}
interface ReservationRequest { slotId: number; visitors: number; contactName: string; contactPhone: string }
interface ReservationView {
  id: number; code: string; status: ReservationStatus; statusLabel: string
  expired: boolean; cancellable: boolean; visitors: number; contactName: string; contactPhone: string
  slotId: number; visitDate: LocalDate; startTime: LocalTime; endTime: LocalTime
  createdAt: LocalDateTime; cancelledAt: LocalDateTime | null; verifiedAt: LocalDateTime | null
}

// ---------- 内容后台 ----------
/** 后台列表 / 详情共有的字段 */
interface AdminContentMeta {
  status: ContentStatus; statusLabel: string; version: number
  creatorId: number; creatorName: string; viewCount: number
  createdAt: LocalDateTime; updatedAt: LocalDateTime; publishedAt: LocalDateTime | null
}
interface AdminItemView extends AdminContentMeta {
  id: number; name: string; categoryId: number | null; categoryName: string | null
  level: HeritageLevel | null; levelLabel: string | null; region: string | null; summary: string | null
}
interface AdminItemDetail extends AdminItemView { content: string | null }
interface ItemRequest {
  name: string; categoryId?: number | null; level?: HeritageLevel | null; region?: string
  summary?: string; content?: string; version?: number
}
interface RelatedItemView { id: number; name: string; status: ContentStatus; statusLabel: string }
interface AdminInheritorView extends AdminContentMeta {
  id: number; name: string; level: HeritageLevel | null; levelLabel: string | null; region: string | null
  birthYear: number | null; summary: string | null
}
interface AdminInheritorDetail extends AdminInheritorView { content: string | null; items: RelatedItemView[] }
interface InheritorRequest {
  name: string; level?: HeritageLevel | null; region?: string; birthYear?: number | null
  summary?: string; content?: string; itemIds?: number[]; version?: number
}
interface ExhibitionItemView {
  itemId: number; name: string; status: ContentStatus; statusLabel: string; sortOrder: number; note: string | null
}
interface AdminExhibitionView extends AdminContentMeta {
  id: number; name: string; subtitle: string | null; summary: string | null
  startDate: LocalDate | null; endDate: LocalDate | null
}
interface AdminExhibitionDetail extends AdminExhibitionView { content: string | null; items: ExhibitionItemView[] }
interface ExhibitionItemRequest { itemId: number; note?: string | null }
interface ExhibitionRequest {
  name: string; subtitle?: string; summary?: string; content?: string
  startDate?: LocalDate | null; endDate?: LocalDate | null; items?: ExhibitionItemRequest[]; version?: number
}
interface ReasonRequest { reason?: string }
interface AuditLogView {
  id: number; type: ContentType; typeLabel: string; contentId: number; contentName: string
  action: AuditAction; actionLabel: string
  fromStatus: ContentStatus; fromStatusLabel: string; toStatus: ContentStatus; toStatusLabel: string
  reason: string | null; contentVersion: number; operatorId: number; operatorName: string; createdAt: LocalDateTime
}

// ---------- 媒体 ----------
interface MediaView {
  id: number; originalName: string; kind: MediaKind; kindLabel: string; contentType: string
  size: number; width: number | null; height: number | null
  url: string; thumbnailUrl: string | null; refCount: number; uploaderName: string | null; createdAt: LocalDateTime
}
interface MediaCheckView {
  exists: boolean; media: MediaView | null; chunkSize: number; totalChunks: number; uploadedChunks: number[]
}
interface MergeRequest { md5: string; filename: string; size: number }

// ---------- 审核台 ----------
interface AuditTaskView {
  type: ContentType; typeLabel: string; contentId: number; name: string
  creatorId: number; creatorName: string; version: number; republish: boolean; submittedAt: LocalDateTime
}
interface FieldDiff { label: string; before: string | null; after: string | null; changed: boolean }
interface AuditDetailView {
  type: ContentType; typeLabel: string; contentId: number; name: string
  status: ContentStatus; statusLabel: string; version: number
  creatorId: number; creatorName: string; updatedAt: LocalDateTime; publishedAt: LocalDateTime | null
  lastSnapshotNo: number | null; lastSnapshotAt: LocalDateTime | null
  fields: FieldDiff[]; history: AuditLogView[]
}
interface AuditDecisionRequest { version: number; reason?: string }

// ---------- 评论管理 ----------
interface AdminCommentView {
  id: number; type: ContentType; typeLabel: string; targetId: number; targetName: string
  userId: number; username: string; nickname: string; content: string
  status: CommentStatus; statusLabel: string; hiddenReason: string | null; hiddenByName: string | null
  hiddenAt: LocalDateTime | null; createdAt: LocalDateTime
}

// ---------- 系统管理 ----------
interface AdminUserView {
  id: number; username: string; nickname: string; role: Role; roleLabel: string
  enabled: boolean; createdAt: LocalDateTime; updatedAt: LocalDateTime
}
interface CreateUserRequest { username: string; password: string; nickname?: string; role: Role }
interface UpdateRoleRequest { role: Role }
interface UpdateStatusRequest { enabled: boolean }
interface ResetPasswordRequest { newPassword: string }
interface AdminCategoryView {
  id: number; name: string; description: string | null; sortOrder: number; enabled: boolean
  createdAt: LocalDateTime; updatedAt: LocalDateTime
}
interface CategoryRequest { name: string; description?: string; sortOrder?: number }
interface AdminSlotView {
  id: number; visitDate: LocalDate; startTime: LocalTime; endTime: LocalTime
  capacity: number; reserved: number; remaining: number; enabled: boolean; note: string | null
  createdAt: LocalDateTime; updatedAt: LocalDateTime
}
interface SlotRequest {
  visitDate: LocalDate; startTime: LocalTime; endTime: LocalTime; capacity: number
  enabled?: boolean; note?: string
}
interface SlotTimeRange { startTime: LocalTime; endTime: LocalTime }
interface SlotBatchRequest {
  fromDate: LocalDate; toDate: LocalDate; times: SlotTimeRange[]; capacity: number
  closedDays?: DayOfWeek[]; note?: string
}
interface SlotBatchResult { created: number; skipped: number }
interface AdminReservationView {
  id: number; code: string; status: ReservationStatus; statusLabel: string
  expired: boolean; visitors: number; contactName: string; contactPhone: string
  userId: number; userNickname: string
  slotId: number; visitDate: LocalDate; startTime: LocalTime; endTime: LocalTime
  createdAt: LocalDateTime; cancelledAt: LocalDateTime | null; verifiedAt: LocalDateTime | null
  verifiedByName: string | null
}
interface VerifyRequest { code: string }

// ---------- 统计 ----------
/** byStatus 按 ContentStatus 定义顺序列出全部状态，没有数据的为 0 */
interface ContentStatsView { type: ContentType; typeLabel: string; total: number; byStatus: NamedCount[] }
interface AdminOverviewView {
  contents: ContentStatsView[]   // 三类内容各状态数量
  pendingAudits: number          // 当前待审核总数
  totalUsers: number
  newUsers7d: number             // 最近 7 天（含今天）新注册的账号数
  usersByRole: NamedCount[]
  commentsByStatus: NamedCount[]
  favorites: number
  todayBookings: number          // 今天参观的有效预约数（不含已取消）
  todayVisitors: number          // 今天参观的预约人数（不含已取消）
}
interface AuditTypeStat {
  type: ContentType; typeLabel: string
  pending: number                // 当前待审数量，不受日期区间影响
  submitted: number; approved: number; rejected: number; offline: number
  approvalRate: number | null    // 通过 / (通过 + 驳回)，区间内没有审核结论时为 null
}
interface AuditDailyStat { date: LocalDate; submitted: number; approved: number; rejected: number; offline: number }
interface AuditStatsView {
  from: LocalDate; to: LocalDate; byAction: NamedCount[]; byType: AuditTypeStat[]; daily: AuditDailyStat[]
}
interface ReservationDailyStat {
  date: LocalDate
  slots: number; capacity: number      // 当天全部时段数和名额之和（含已停止预约的时段）
  bookings: number; visitors: number   // 不含已取消
  verifiedVisitors: number             // 已核销（实际到场）人数
  cancelledBookings: number
}
interface ReservationTrendView {
  from: LocalDate; to: LocalDate; bookings: number; visitors: number
  verifiedVisitors: number; cancelledBookings: number; daily: ReservationDailyStat[]
}
```

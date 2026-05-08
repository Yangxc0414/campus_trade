# 功能与数据库对应关系整理

更新日期：2026-04-15

## 1. 文档目的

这份文档基于当前仓库中的前端页面、后端控制器与服务、Oracle 11g schema 脚本整理而成，用来回答三个问题：

1. 当前每个业务功能到底落在哪些页面、接口、服务和数据表上。
2. Oracle 中的数据表、主键、外键、索引、视图、序列、触发器、过程、函数、表空间、大对象，分别服务于哪些功能。
3. 目前哪些功能与数据库的关系已经比较稳，哪些地方还存在可以继续收紧或继续演进的空间。

核心依据文件包括：

- `frontend/src/App.jsx`
- `frontend/src/pages/*.jsx`
- `backend/src/main/java/com/campus/trade/controller/*.java`
- `backend/src/main/java/com/campus/trade/service/*.java`
- `backend/src/main/java/com/campus/trade/config/OracleSchemaValidator.java`
- `sql/oracle11g_schema.sql`
- `sql/create_user_and_tablespace.sql`

## 2. 总体结论

当前仓库的数据库已经不是“页面存数据的地方”，而是整个平台的业务真相源，关系可以概括为：

- 用户、商品、订单、评价、举报、聊天、客服、公告、通知，全部有明确主表。
- 商品审核、订单状态流转、数据库审计，不只改主表，还会额外留下日志。
- 统计分析不只依赖 Java 现算，还真实使用了 Oracle 视图、函数、过程、物化视图和调度任务。
- AI 助手不直接写数据库，也不自己维护订单、库存、审核状态，只读取后端整理好的上下文后输出建议或草稿。

一句话概括当前设计：

> 前端负责交互，Spring Boot 负责业务规则与受控 AI 调用，Oracle 11g 负责真实业务数据、约束、审计与分析对象。

## 3. 架构分层与职责

| 层次 | 当前实现 | 主要职责 |
| --- | --- | --- |
| 前端展示层 | React + Vite + 桌面工作台入口 | 展示商品、订单、客服、管理后台、统计结果 |
| 后端业务层 | Spring Boot + Security + JPA + JWT | 鉴权、业务校验、状态流转、通知、AI 受控调用 |
| 数据真相源 | Oracle 11g | 保存真实业务数据、执行约束、提供统计对象、承担审计 |
| AI 助手层 | DeepSeek Chat API | 输出草稿、建议、总结，不直接变更业务状态 |

## 4. 功能到页面、接口、服务、数据库的对应关系

### 4.1 用户认证与账号资料

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 注册 / 登录 / 退出 | `AuthPage.jsx` | `/api/auth/register` `/api/auth/login` `/api/auth/logout` | `AuthService` `SessionService` | `USER_INFO` `USER_SESSION` | 用户主信息与登录会话分表保存 |
| 查看个人信息 | `ProfilePage.jsx` | `/api/users/me` | `UserService` | `USER_INFO` | 资料信息不与登录状态混存 |
| 修改资料 / 密码 | `ProfilePage.jsx` | `/api/users/me` `/api/users/me/password` | `UserService` `SessionService` | `USER_INFO` `USER_SESSION` | 改密码后会批量失效旧会话 |
| 查看登录会话 | `ProfilePage.jsx` | `/api/users/me/sessions` | `SessionService` | `USER_SESSION` | 会话表保存 token、设备信息、IP、状态、失效原因 |
| 管理员调整角色 | `AdminPage.jsx` | `/api/admin/users/{userId}/role` | `UserService` | `USER_INFO` | 角色字段在用户主表中维护 |

### 4.2 商品发布、浏览、求购与审核

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 商品列表 / 搜索 / 筛选 | `HomePage.jsx` | `/api/products` | `ProductService` | `PRODUCT` `CATEGORY` | 商品主表同时承载出售与求购 |
| 商品详情 | `ProductDetailPage.jsx` | `/api/products/{productId}` | `ProductService` | `PRODUCT` `CATEGORY` | 详情页会联动库存、审核说明、评价能力 |
| 商品图片读取 | 商品详情页 / 卡片 | `/api/products/{productId}/image` | `ProductService` | `PRODUCT.PRODUCT_IMAGE` | 图片以 `BLOB` 保存 |
| 发布商品 / 求购 | `PublishPage.jsx` | `/api/products` | `ProductService` | `PRODUCT` `CATEGORY` | `LISTING_TYPE` 区分 `SALE` 和 `WANTED` |
| 修改商品 | `PublishPage.jsx` | `/api/products/{productId}` | `ProductService` | `PRODUCT` | 普通用户修改后重新进入待审核 |
| 下架商品 | 商品页 / 后台 | `/api/products/{productId}` | `ProductService` | `PRODUCT` `PRODUCT_AUDIT_LOG` | 实际是改状态，不是直接硬删除 |
| 商品审核 | `AdminPage.jsx` | `/api/products/{productId}/audit` | `ProductService` | `PRODUCT` `PRODUCT_AUDIT_LOG` | 管理员审核会写审核日志并通知卖家 |
| 管理员永久删除商品 | `AdminPage.jsx` | `/api/admin/products/{productId}` | `ProductService` | `PRODUCT` 及关联表 | 只有无订单、聊天、举报、评价历史时才允许硬删除 |

### 4.3 订单中心与库存流转

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 创建订单 | `OrdersPage.jsx` / 商品详情页 | `/api/orders` | `OrderService` `ProductService` | `ORDERS` `ORDER_ITEM` `PRODUCT` | 创建订单时先锁库存，再落订单 |
| 买家订单列表 | `OrdersPage.jsx` | `/api/orders/my` | `OrderService` | `ORDERS` `ORDER_ITEM` `ORDER_STATUS_LOG` | 展示订单明细与状态流转 |
| 卖家订单列表 | `OrdersPage.jsx` | `/api/orders/sales` | `OrderService` | `ORDERS` `ORDER_ITEM` `ORDER_STATUS_LOG` | 卖家视角核对履约进度 |
| 支付订单 | `OrdersPage.jsx` | `/api/orders/{orderId}/pay` | `OrderService` | `ORDERS` `ORDER_STATUS_LOG` | 从待支付转已支付 |
| 取消订单 | `OrdersPage.jsx` | `/api/orders/{orderId}/cancel` | `OrderService` `ProductService` | `ORDERS` `ORDER_STATUS_LOG` `PRODUCT` | 取消时释放锁定库存 |
| 完成订单 | `OrdersPage.jsx` | `/api/orders/{orderId}/complete` | `OrderService` `ProductService` | `ORDERS` `ORDER_STATUS_LOG` `PRODUCT` | 完成时增加已售数量，必要时改商品为已售 |
| 超时自动取消 | 后台定时任务 | 无页面直连 | `OrderExpirationScheduler` `OrderService` | `ORDERS.EXPIRE_TIME` | 定时扫描待支付超时订单并释放库存 |

### 4.4 买卖双方聊天与议价

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 查看会话列表 | `MessagesPage.jsx` | `/api/chat/conversations` | `ChatService` | `CHAT_CONVERSATION` | 会话维度维护未读数和最后消息摘要 |
| 查看会话详情 | `MessagesPage.jsx` | `/api/chat/conversations/{conversationId}` | `ChatService` | `CHAT_MESSAGE` | 读取消息明细并更新已读状态 |
| 联系卖家 / 买家 | 商品详情页 | `/api/chat/product/{productId}/contact` | `ChatService` | `CHAT_CONVERSATION` `CHAT_MESSAGE` | 首次联系会自动写入商品卡片消息 |
| 发送普通消息 | `MessagesPage.jsx` | `/api/chat/conversations/{conversationId}/messages` | `ChatService` | `CHAT_MESSAGE` | 文本消息与卡片消息共表存储 |
| 发起议价 | `MessagesPage.jsx` | `/api/chat/conversations/{conversationId}/offers` | `ChatService` | `CHAT_MESSAGE` | 议价卡也是消息的一种 |
| 接受 / 拒绝议价 | `MessagesPage.jsx` | `/api/chat/messages/{messageId}/offer/accept` `/reject` | `ChatService` `OrderService` | `CHAT_MESSAGE` `ORDERS` `ORDER_ITEM` | 接受议价后才创建订单 |

### 4.5 评价、信誉与举报

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 商品评价列表 | 商品详情页 | `/api/products/{productId}/reviews` `GET` | `ReviewService` | `REVIEW` | 展示多维评分和文字评价 |
| 提交评价 | 商品详情页 | `/api/products/{productId}/reviews` `POST` | `ReviewService` | `REVIEW` | 仅成交后可评，且一人一商品一评 |
| 卖家信誉汇总 | 商品卡片 / 详情 / 个人页 / 管理后台 | 非独立接口，服务聚合 | `SellerRatingService` | `REVIEW` `ORDERS` `PRODUCT` `REPORT` | 信誉是汇总结果，不单独维护总表 |
| 提交举报 | 商品详情页 | `/api/products/{productId}/reports` | `ReportService` | `REPORT` | 举报原因进入主表，防止重复待处理举报 |
| 管理员处理举报 | `AdminPage.jsx` | `/api/admin/reports/{reportId}/process` | `ReportService` | `REPORT` `PRODUCT` | 举报成立会联动商品下架 |

### 4.6 客服会话、AI 自动回复与实时同步

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 创建客服会话 | `SupportPage.jsx` | `/api/support/conversations` | `SupportService` | `SUPPORT_CONVERSATION` `SUPPORT_MESSAGE` | 当前是一用户一会话模式 |
| 客服会话列表 | `SupportPage.jsx` | `/api/support/conversations` | `SupportService` | `SUPPORT_CONVERSATION` | 保存最近消息、未读数、AI 开关 |
| 客服消息详情 | `SupportPage.jsx` | `/api/support/conversations/{conversationId}` | `SupportService` | `SUPPORT_MESSAGE` | 读取后回写已读状态 |
| 发送客服消息 | `SupportPage.jsx` | `/api/support/conversations/{conversationId}/messages` | `SupportService` | `SUPPORT_MESSAGE` | 用户和管理员共用同一消息表 |
| 切换 AI 优先 / 人工优先 | `SupportPage.jsx` | `/api/support/conversations/{conversationId}/ai-preference` | `SupportService` | `SUPPORT_CONVERSATION.AI_ASSISTANT_ENABLED` | 会话级 AI 偏好 |
| AI 自动回复 | `SupportPage.jsx` | 无独立前端接口 | `SupportAutoReplyService` | `SUPPORT_MESSAGE` `SUPPORT_CONVERSATION` | AI 回复最终落在客服消息表中 |
| 客服实时同步 | `SupportPage.jsx` | `/api/support/stream` | `SupportRealtimeService` | 无新增业务表 | 通过 SSE 推送会话变化，不靠整页轮询 |

### 4.7 公告、站内通知与管理后台维护

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 前台公告展示 | 首页等 | `/api/notices` | `NoticeService` | `SYSTEM_NOTICE` | 只展示启用公告 |
| 后台公告管理 | `AdminPage.jsx` | `/api/admin/notices` 及子路由 | `NoticeService` | `SYSTEM_NOTICE` | 支持置顶、启用、停用、删除 |
| 订单 / 审核 / 举报通知 | 站内提醒组件 | `/api/notifications` | `UserNotificationService` | `USER_NOTIFICATION` | 针对用户的定向提醒 |
| 通知已读 / 全部已读 | 前端通知入口 | `/api/notifications/{id}/read` `/read-all` | `UserNotificationService` | `USER_NOTIFICATION` | 已读状态与已读时间分字段保存 |
| 分类维护 | `AdminPage.jsx` | `/api/categories` | `CategoryService` | `CATEGORY` | 分类是商品发布和统计的基础维表 |
| CSV 导出 / 导入 | `AdminPage.jsx` | `/api/admin/export/*` `/api/admin/import/*` | `AdminDataService` | `USER_INFO` `PRODUCT` `ORDERS` `REPORT` `CATEGORY` | 后台导出导入都依赖真实业务表 |

### 4.8 管理员桌面工作台与运营视角

| 功能 | 前端页面 | 主要接口 | 主要服务 | 核心表 / 对象 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 网页管理后台 | `AdminPage.jsx` | `/api/admin/*` | `AdminController` 聚合多个服务 | 多表 | 审核、举报、订单、用户、统计、数据库对象统一入口 |
| 管理员 / 客服工作台 | `OpsWorkbenchPage.jsx` | 复用 `/api/admin/dashboard` `/api/support/*` `/api/notices` 等 | 多服务协同 | 多表 | 桌面值守视图，偏运营和客服值守 |
| 订单中心优化视图 | `OrdersPage.jsx` | `/api/orders/*` | `OrderService` | `ORDERS` `ORDER_ITEM` `ORDER_STATUS_LOG` | 更偏“问题排查”和状态核对 |
| 管理员个人信息页 | `ProfilePage.jsx` | `/api/users/me` 等 | `UserService` `SessionService` | `USER_INFO` `USER_SESSION` | 将账号安全与管理入口收在一起 |

### 4.9 AI 助手与数据库的对应关系

| AI 助手 | 前端入口 | 接口 | 读取的主要业务上下文 | 是否直接改库 | 结果落点 |
| --- | --- | --- | --- | --- | --- |
| 发布助手 | `PublishPage.jsx` | `/api/ai/publish-assistant/draft` | 商品标题、描述、价格、分类、发布类型 | 否 | 返回润色草稿 |
| 客服回复助手 | 管理员客服页 | `/api/ai/support-assistant/reply` | 客服会话摘要、消息上下文 | 否 | 返回回复草稿 |
| 客服自动回复 | `SupportPage.jsx` | 服务内部触发 | `SUPPORT_CONVERSATION` `SUPPORT_MESSAGE` | 否 | 生成后写入客服消息表 |
| 商品审核助手 | `AdminPage.jsx` | `/api/ai/audit-assistant/product` | 商品信息、审核说明、状态 | 否 | 返回审核建议 |
| 举报审核助手 | `AdminPage.jsx` | `/api/ai/audit-assistant/report` | 举报内容、商品信息、处理上下文 | 否 | 返回处理建议 |
| 商品总结分析助手 | `AdminPage.jsx` | `/api/ai/product-insight-assistant/summary` | 热门商品、分类销量、库存压力、上架时长等统计快照 | 否 | 返回运营总结与建议 |

结论：

- AI 助手不直接连数据库执行 SQL。
- AI 读取的是后端服务整理后的受控上下文。
- 高风险动作，如审核通过、举报成立、商品下架、订单取消，仍由普通业务接口执行，不由 AI 直接执行。

## 5. 数据表到业务职责的对应关系

| 数据表 | 主要职责 | 直接服务的功能 |
| --- | --- | --- |
| `USER_INFO` | 用户主数据、角色、联系方式 | 注册登录、资料页、角色管理 |
| `CATEGORY` | 商品分类维表 | 商品发布、筛选、统计、后台维护 |
| `PRODUCT` | 统一挂牌表，承载出售与求购 | 商品发布、求购、库存、审核、详情、统计 |
| `ORDERS` | 订单主表 | 下单、支付、取消、完成、订单中心 |
| `ORDER_ITEM` | 订单明细表 | 多商品明细、销量统计、分类销量 |
| `REVIEW` | 多维评价表 | 评价、信誉画像 |
| `REPORT` | 举报主表 | 举报提交、举报处理 |
| `USER_SESSION` | 登录会话、token 状态 | 登录校验、会话列表、强制失效 |
| `PRODUCT_AUDIT_LOG` | 商品状态与审核日志 | 发布、审核、下架、库存变动记录 |
| `ORDER_STATUS_LOG` | 订单流转日志 | 创建、支付、取消、完成、自动取消 |
| `CHAT_CONVERSATION` | 买卖双方会话摘要 | 聊天列表、未读数、最后消息 |
| `CHAT_MESSAGE` | 买卖双方消息明细 | 普通消息、商品卡片、议价卡片 |
| `SUPPORT_CONVERSATION` | 客服会话摘要 | 客服列表、未读数、AI 接待偏好 |
| `SUPPORT_MESSAGE` | 客服消息明细 | 用户咨询、管理员回复、AI 自动回复 |
| `SYSTEM_NOTICE` | 全站公告 | 首页公告、维护通知、后台公告中心 |
| `USER_NOTIFICATION` | 定向站内消息 | 审核结果、订单通知、举报结果 |
| `BUSINESS_AUDIT_LOG` | 数据库级业务审计 | Oracle 审计、后台数据库展示 |

## 6. Oracle 对象与业务功能的对应关系

当前 `sql/oracle11g_schema.sql` 中对象数量如下：

| 对象类型 | 数量 | 业务意义 |
| --- | --- | --- |
| 数据表 | 17 | 覆盖用户、商品、订单、评价、举报、聊天、客服、公告、通知、审计 |
| 序列 | 17 | 与主表一一对应，用于主键生成 |
| 触发器 | 23 | 自动填充主键、维护时间、写审计 |
| 索引 | 29 | 支撑筛选、排序、会话、通知、审计查询 |
| 视图 | 1 | 热门商品排行 |
| 物化视图 | 1 | 用户交易额快照 |
| 过程 | 3 | 审计写入、交易额统计、快照刷新 |
| 函数 | 2 | 审计转义、可售库存计算 |
| 调度任务 | 1 | 定时刷新物化视图 |

### 6.1 表空间与数据库用户

| 类型 | 名称 | 当前用途 |
| --- | --- | --- |
| 数据表空间 | `CAMPUS_TRADE_DATA` | 存放业务表 |
| 索引表空间 | `CAMPUS_TRADE_IDX` | 存放普通索引 |
| LOB 表空间 | `CAMPUS_TRADE_LOB` | 存放图片与长文本 |
| 应用 schema 用户 | `CAMPUS_TRADE_APP` | 建表、建对象、应用连接 |
| 运行用户 | `CAMPUS_TRADE_RUNTIME` | 受限运行 |
| 只读用户 | `CAMPUS_TRADE_READONLY` | 只读查询 |
| 审计用户 | `CAMPUS_TRADE_AUDITOR` | 只读审计对象 |

对应脚本：`sql/create_user_and_tablespace.sql`

### 6.2 主键、外键、唯一约束

这部分不是“为了满足课程要求而列出来”，而是直接约束业务行为：

- `PK_*`：所有主表都有显式主键。
- `FK_PRODUCT_SELLER`、`FK_PRODUCT_CATEGORY`：商品必须归属卖家和分类。
- `FK_ORDER_ITEM_ORDER`、`FK_ORDER_ITEM_PRODUCT`：订单明细必须绑定订单和商品。
- `UK_REVIEW_USER_PRODUCT`：同一用户不能重复评价同一商品。
- `UK_CHAT_CONV_PRODUCT_BUYER`：同一商品和参与者之间只保留一条会话。
- `UK_SUPPORT_CONV_USER`：当前客服设计为“一用户一会话”。
- `UK_USER_SESSION_TOKEN`：一个 token 对应唯一会话。

### 6.3 检查约束

数据库中已经把一部分关键业务规则落到了 `CHECK` 上：

- `CK_PRODUCT_STATUS`：约束商品状态。
- `CK_PRODUCT_LISTING_TYPE`：约束出售 / 求购类型。
- `CK_PRODUCT_QTY_BALANCE`：约束已售数 + 锁定数不能超过总库存。
- `CK_PRODUCT_LISTING_INVENTORY`：约束求购类型不允许带成交库存。
- `CK_ORDER_STATUS`：约束订单状态。
- `CK_REVIEW_RATING`：约束评分范围。
- `CK_REPORT_STATUS`：约束举报状态。
- `CK_CHAT_MSG_TYPE`、`CK_CHAT_MSG_OFFER_STATUS`：约束聊天消息类型和议价状态。
- `CK_SUPPORT_CONV_AI_ENABLED`：约束客服会话 AI 开关。

### 6.4 索引

索引与业务页面的关系非常直接：

- `IDX_PRODUCT_*`：支撑首页商品筛选、卖家商品列表、后台商品审核列表。
- `IDX_ORDER_*`：支撑订单中心按状态、买家、超时时间查询。
- `IDX_REPORT_*`：支撑举报列表和处理台。
- `IDX_CHAT_*`：支撑消息页按最近消息排序与明细读取。
- `IDX_SUPPORT_*`：支撑客服会话页按最近消息和用户维度查询。
- `IDX_NOTICE_STATUS`：支撑公告展示与后台筛选。
- `IDX_USER_NOTIFICATION_USER`：支撑站内通知按用户和未读状态读取。
- `IDX_BUSINESS_AUDIT_*`：支撑审计日志按实体和时间查询。

### 6.5 大对象 LOB

| 字段 | 类型 | 业务用途 |
| --- | --- | --- |
| `PRODUCT.PRODUCT_IMAGE` | `BLOB` | 商品图片 |
| `SYSTEM_NOTICE.CONTENT` | `CLOB` | 公告长文本 |
| `BUSINESS_AUDIT_LOG.OLD_DATA` | `CLOB` | 审计前快照 |
| `BUSINESS_AUDIT_LOG.NEW_DATA` | `CLOB` | 审计后快照 |

### 6.6 视图、函数、过程、物化视图、调度任务

| 对象 | 类型 | 直接服务的功能 |
| --- | --- | --- |
| `HOT_PRODUCTS` | 视图 | 热门商品排行榜、后台统计、AI 商品总结 |
| `USER_TOTAL_TRADE` | 过程 | 用户交易额摘要、后台用户交易信息 |
| `FN_PRODUCT_AVAILABLE_QTY` | 函数 | 商品详情页可售数量、库存一致性校验 |
| `WRITE_BUSINESS_AUDIT_LOG` | 过程 | 统一写数据库审计日志 |
| `MV_USER_TRADE_SNAPSHOT` | 物化视图 | 用户交易排行榜、后台数据库展示 |
| `REFRESH_USER_TRADE_SNAPSHOT` | 过程 | 手动或定时刷新快照 |
| `JOB_REFRESH_TRADE_SNAPSHOT` | 调度任务 | 周期刷新物化视图 |

## 7. 当前实现中比较稳的对应关系

### 7.1 商品与库存

商品库存不是挂在订单表里，而是由 `PRODUCT` 主表统一维护：

- `TOTAL_QUANTITY`
- `SOLD_QUANTITY`
- `RESERVED_QUANTITY`

然后由：

- 订单创建时锁库存
- 订单取消时释放库存
- 订单完成时转为已售库存

这让“库存真相”始终只有一份。

### 7.2 订单与日志

订单主状态在 `ORDERS`，但过程痕迹在 `ORDER_STATUS_LOG`，所以既保留了当前状态，也保留了状态变化历史。

### 7.3 商品审核与举报处理

商品审核不只改 `PRODUCT.STATUS`，还额外写 `PRODUCT_AUDIT_LOG`；举报处理不只改 `REPORT.STATUS`，举报成立还会联动商品状态。说明“审核事实”和“商品当前状态”是拆开的。

### 7.4 客服与 AI 自动回复

AI 客服没有自己的独立会话表，而是复用 `SUPPORT_CONVERSATION + SUPPORT_MESSAGE`，这意味着：

- 前端看到的所有客服消息都来自同一真相源。
- 管理员、用户、AI 三方沟通上下文天然一致。
- SSE 推送只需要围绕同一会话模型工作。

### 7.5 Oracle 对象真的参与了运行时

这不是纸面设计。后端已经通过 `OracleAnalyticsService` 和 `OracleFeatureService` 直接使用并展示：

- 视图
- 过程
- 函数
- 物化视图
- 调度任务
- 用户 / 角色 / 表空间 / LOB / 授权

## 8. 当前仍值得继续反思的地方

### 8.1 客服会话目前是一用户一会话

`UK_SUPPORT_CONV_USER` 让当前客服系统更简单，但也意味着：

- 订单问题、审核申诉、举报问题、账号问题，都会混在同一条客服主会话里。
- 未来如果要做真正的工单制，建议增加“工单类型 / 工单状态 / 来源业务单号”等字段，甚至拆出工单主表。

### 8.2 `PRODUCT` 同时承载出售和求购，设计高效但耦合较高

优点是不用多建一套求购表。

代价是：

- 所有库存、审核、状态、展示逻辑都要时刻考虑 `LISTING_TYPE`。
- 后续如果求购功能出现完全不同的流程，可能要继续扩字段，或者拆表重构。

### 8.3 数据库级审计覆盖面还可以继续扩

当前 `BUSINESS_AUDIT_LOG` 重点覆盖了：

- 用户
- 商品
- 订单
- 公告

但对于：

- 举报处理
- 客服会话
- 买卖聊天

还没有同等级别的数据库触发器审计。如果以后要做更强的可追责性，这部分可以继续补。

### 8.4 Oracle 启动校验与最新功能还有一处轻微脱节

客服会话现在已经有 `AI_ASSISTANT_ENABLED` 字段和 `CK_SUPPORT_CONV_AI_ENABLED` 约束，但 `OracleSchemaValidator` 当前对 `SUPPORT_CONVERSATION` 的必需列校验里还没有把这个字段纳入进去，说明：

- 数据库功能已经升级到了新版本。
- 启动时的结构校验清单还需要再同步一次。

这属于“功能已落地，但验证清单略滞后”，不是主链路设计错误。

## 9. 最后总结

从整个仓库来看，当前“功能和数据库”的关系已经比较清晰：

- 用户、商品、订单、评价、举报、聊天、客服、公告、通知，都有稳定落点。
- 高风险动作仍由普通业务接口完成，没有交给 AI 直接执行。
- Oracle 特性不是装饰，而是真实承担了约束、审计、统计和运行时验证。
- 前端页面、后端接口、服务逻辑和数据库对象之间，已经形成了比较完整的一一映射关系。

如果后续继续迭代，最自然的方向不是盲目继续加表，而是继续做这三件事：

1. 把客服从“单会话”逐步演进为“可分类型、可跟踪状态”的工单体系。
2. 把数据库级审计覆盖到更多高风险业务动作。
3. 让 `OracleSchemaValidator` 持续和最新 schema 保持完全同步。


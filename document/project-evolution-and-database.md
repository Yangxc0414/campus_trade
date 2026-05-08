# 校园交易平台项目迭代过程与数据库设计说明

## 1. 文档说明

本文档放在项目最外层 `document/` 目录下，用来补足根目录 `doc.md` 的不足，并结合当前仓库中的：

- 早期需求文档 `doc.md`
- 当前总建库脚本 `sql/oracle11g_schema.sql`
- Oracle 用户与表空间脚本 `sql/create_user_and_tablespace.sql`
- 各阶段升级脚本
- 当前前后端代码与测试

对项目从 `2026/03/09` 开始的逐步完善过程做一次完整梳理。

需要特别说明两点：

- `2026/03/09 - 2026/03/15` 这一周没有对应提交历史，主要依据 `doc.md` 中的最早需求和当前仓库结构做“起步阶段”推断。
- 本文档强调“演进过程 + 数据库体现 + 关键代码”，因此既会写功能，也会写数据库对象、约束、审计、安全分层和实现细节。

---

## 2. 项目当前最终形态

当前项目已经不是一个只有“卖货”的课程设计雏形，而是一个覆盖：

- 商品出售
- 商品求购
- 商品审核
- 订单流转
- 买卖双方聊天
- 议价协商与协商订单
- 评价与信誉画像
- 举报与处理
- 站内通知
- 公告维护
- 客服会话
- Oracle 特色对象展示
- DeepSeek 驱动的多个受控 AI 助手

的校园交易平台。

当前技术形态如下：

- 前端：`React + Vite`
- 后端：`Spring Boot + Spring Security + JPA + JWT`
- 数据库：`Oracle 11g`
- AI：`DeepSeek Chat Completions API`
- 实时能力：`SSE`

当前架构最重要的两个原则是：

1. 业务真相源始终留在现有后端和 Oracle 数据库中。
2. AI 只能通过后端受控上下文获取信息，只能“生成建议/草稿”，不能直接写业务状态。

---

## 3. 按周迭代过程

## 3.1 2026/03/09 - 2026/03/15：起步阶段，只做基础卖货闭环

这一周主要根据 `doc.md` 推断，是项目的最初版本。

- 业务目标：先做出校园二手平台最基本的“注册登录 -> 发布商品 -> 浏览商品 -> 下单 -> 评价 -> 举报”主链路。
- 功能范围：当时还是典型的“卖货系统”，还没有求购、没有站内聊天、没有客服、没有 AI agent。
- 角色模型：只有普通用户和管理员两类角色。
- 系统结构：`浏览器 -> Java Web 服务 -> Oracle 11g`。

这一阶段数据库的核心体现，是 `doc.md` 中最早的实体设计：

- `USER_INFO`
- `CATEGORY`
- `PRODUCT`
- `ORDERS`
- `ORDER_ITEM`
- `REVIEW`
- `REPORT`

这一版数据库设计已经具备课程设计要求中的基础 Oracle 对象：

- 表：承载用户、商品、订单、评价、举报等核心数据。
- 主键：每张主表都有单列主键。
- 外键：如 `PRODUCT -> USER_INFO/CATEGORY`、`ORDER_ITEM -> ORDERS/PRODUCT`。
- 索引：最早就强调对商品名建立索引，支持搜索。
- 视图：最早已有 `HOT_PRODUCTS` 的思路。
- 序列：最早就要求用序列生成主键。
- 触发器：最早设计里已经提出订单变化带动商品状态变化。
- 存储过程：最早设计里已经提出 `user_total_trade` 这类统计过程。
- 大对象：商品图片从一开始就用 `BLOB` 保存。

这一周的意义在于：项目先把“交易平台”站住了，但此时仍然是一个偏静态、偏单线条、偏课程设计模板化的版本。

## 3.2 2026/03/16 - 2026/03/22：从单件卖货走向库存、通知和商品咨询

这一周开始能从 SQL 升级脚本看到明确证据：

- `sql/oracle11g_chat_seed.sql`
- `sql/oracle11g_product_chat_cleanup.sql`
- `sql/oracle11g_product_inventory_upgrade.sql`
- `sql/oracle11g_order_notification_upgrade.sql`

这一阶段的重点，不再只是“能卖”，而是让交易过程更像真实平台。

业务能力上的变化主要包括：

- 商品咨询开始成形，平台不再是静态商品页。
- 商品从“默认单件”升级为支持库存数量。
- 订单出现超时与通知闭环。
- 用户可以收到审核、订单、举报等站内提醒。

数据库层的重要变化主要体现在：

- `PRODUCT` 增加库存语义字段：
  - `TOTAL_QUANTITY`
  - `SOLD_QUANTITY`
  - `RESERVED_QUANTITY`
- `ORDERS` 增加 `EXPIRE_TIME`，为超时未支付订单释放库存做准备。
- 通知链路开始沉淀为 `USER_NOTIFICATION`。
- 订单、商品状态变更开始更适合写入日志表，而不是只改主表状态。

对应到当前代码，可以看到这些思路最终落在：

- `backend/src/main/java/com/campus/trade/service/ProductService.java`
- `backend/src/main/java/com/campus/trade/service/OrderExpirationScheduler.java`
- `backend/src/main/java/com/campus/trade/service/UserNotificationService.java`

这一周把项目从“单次发布、单次购买”的课堂模型，推进到了“有库存、有超时、有通知、有咨询”的平台模型。

## 3.3 2026/03/23 - 2026/03/29：数据库能力大幅升级，平台从卖货扩展为交易中台

这是项目最关键的一周，数据库对象和业务能力都发生了大扩张。直接证据来自：

- `sql/oracle11g_chat_upgrade.sql`
- `sql/oracle11g_chat_negotiation_upgrade.sql`
- `sql/oracle11g_reputation_upgrade.sql`
- `sql/oracle11g_demo_seed.sql`
- `sql/oracle11g_storage_layout.sql`
- `sql/create_user_and_tablespace.sql`
- `sql/oracle11g_security_audit_scheduler_upgrade.sql`
- `sql/oracle11g_advanced_privileges_sys.sql`
- `sql/oracle11g_product_listing_type_upgrade.sql`

这一周之后，项目的数据库已经不再只是“存业务数据”，而是开始承担：

- 会话与消息
- 议价协商
- 信誉评价
- 存储分层
- 权限分层
- 审计留痕
- 物化快照
- 定时任务

这一阶段的关键升级如下。

### 3.3.1 买卖双方聊天与议价

新增并稳定了：

- `CHAT_CONVERSATION`
- `CHAT_MESSAGE`

这两张表不仅支持普通文本消息，还支持：

- `PRODUCT_CARD`
- `OFFER_CARD`
- 系统消息

这意味着聊天不再只是附属功能，而是与商品和订单深度关联的交易通道。当前 `ChatService` 已经支持发送商品卡片、发送报价卡片、接受报价后生成协商订单。

### 3.3.2 信誉体系从“单分值”升级为“多维画像”

`REVIEW` 表被扩展为不仅有总评分，还包括：

- `DESCRIPTION_MATCH_SCORE`
- `COMMUNICATION_SCORE`
- `PUNCTUALITY_SCORE`

再配合 `SellerRatingService`，平台可以算出更接近真实交易体验的卖家画像，而不是只有一个平均分。

### 3.3.3 平台正式支持“求购”

`sql/oracle11g_product_listing_type_upgrade.sql` 是一个非常关键的分界点。

这一升级把 `PRODUCT` 从“出售商品表”升级成“统一挂牌表”，通过 `LISTING_TYPE` 区分：

- `SALE`
- `WANTED`

这代表平台从“只有卖货”正式进化为“出售 + 求购”双模式平台。

同时，数据库通过约束保证：

```sql
CONSTRAINT CK_PRODUCT_LISTING_INVENTORY CHECK (
    LISTING_TYPE = 'SALE' OR (SOLD_QUANTITY = 0 AND RESERVED_QUANTITY = 0)
)
```

即：求购单不能带成交库存和锁定库存，避免同一模型混用时出现脏数据。

### 3.3.4 Oracle 表空间、用户、角色全面分层

这一周不再默认用 `SYSTEM` 做业务账号，而是开始使用专门的应用库方案。

表空间：

- `CAMPUS_TRADE_DATA`
- `CAMPUS_TRADE_IDX`
- `CAMPUS_TRADE_LOB`
- `TEMP`

数据库用户：

- `CAMPUS_TRADE_APP`
- `CAMPUS_TRADE_RUNTIME`
- `CAMPUS_TRADE_READONLY`
- `CAMPUS_TRADE_AUDITOR`

数据库角色：

- `CAMPUS_TRADE_RUNTIME_ROLE`
- `CAMPUS_TRADE_READONLY_ROLE`
- `CAMPUS_TRADE_AUDIT_ROLE`

这一步的意义非常大：项目开始体现真实生产系统的安全思维，不再把“建库用户、运行用户、只读用户、审计用户”混在一起。

### 3.3.5 审计体系落地

新增：

- `BUSINESS_AUDIT_LOG`
- `FN_AUDIT_ESCAPE`
- `WRITE_BUSINESS_AUDIT_LOG`
- 多个审计触发器

重点不是“有日志”，而是“数据库自己能留下结构化变更痕迹”。例如：

- `TRG_AUDIT_USER_INFO`
- `TRG_AUDIT_PRODUCT`
- `TRG_AUDIT_ORDERS`
- `TRG_AUDIT_SYSTEM_NOTICE`

这些触发器会把变更前后的 JSON 片段写入 `CLOB` 字段，便于追踪业务动作。

### 3.3.6 物化视图与调度任务引入

这一周开始，统计分析也不再完全依赖每次现算，而是引入：

- 视图：`HOT_PRODUCTS`
- 物化视图：`MV_USER_TRADE_SNAPSHOT`
- 过程：`REFRESH_USER_TRADE_SNAPSHOT`
- 调度任务：`JOB_REFRESH_TRADE_SNAPSHOT`

这说明项目已经开始把 Oracle 的分析型能力真正用起来，而不是只停留在“增删改查”。

## 3.4 2026/03/30 - 2026/04/05：结构收敛，一键建库与客服体系进入主线

这一周的标志性文件是：

- `sql/oracle11g_schema.sql`
- `sql/oracle11g_support_chat_upgrade.sql`

这说明前面多轮升级之后，数据库结构进入收敛期，形成了更完整的一键建库脚本。

这一周的核心变化有两条。

### 3.4.1 形成统一总 schema

`sql/oracle11g_schema.sql` 不再只是某一个升级补丁，而是把前面多个阶段的对象统一进一份总脚本中。

到当前版本，总 schema 已经包含：

- `17` 张表
- `17` 个序列
- `23` 个触发器
- `29` 个索引
- `1` 个视图
- `1` 个物化视图
- `3` 个过程
- `2` 个函数
- `1` 个调度任务

这意味着数据库从“实验性叠加”进入“可初始化、可复现、可核验”的阶段。

### 3.4.2 客服系统成为独立业务模块

新增：

- `SUPPORT_CONVERSATION`
- `SUPPORT_MESSAGE`

这和买卖双方的商品聊天不是一回事。商品聊天服务于交易，客服会话服务于平台运营、投诉咨询、账号帮助、审核反馈。

在当前代码中，这一模块最终落在：

- `backend/src/main/java/com/campus/trade/service/SupportService.java`
- `backend/src/main/java/com/campus/trade/service/SupportRealtimeService.java`
- `backend/src/main/java/com/campus/trade/controller/SupportController.java`
- `frontend/src/pages/SupportPage.jsx`

这一阶段之后，平台已经从“交易系统”进一步扩展为“交易 + 运维服务系统”。

## 3.5 2026/04/06 - 2026/04/12：联调与稳定化，围绕完整模型收敛体验

这一周在 SQL 脚本上的新增证据相对少，说明重点不再是大规模加表，而是围绕前一周已经形成的完整模型做联调、稳定和体验收敛。

结合当前仓库结构，可以把这一周理解为“系统成型前的整理周”：

- 前后端围绕订单、商品、聊天、客服、通知做统一接口风格整理。
- 首页、详情页、导航和管理端数据面板逐步和最终数据结构对齐。
- Oracle 相关对象不再只存在于 SQL 文件中，而是开始准备被后端运行时校验和后台可视化展示。

这个阶段的价值在于：虽然新增对象没有 03/23 那周那么密集，但系统从“功能拼起来了”走向“结构开始统一了”。

## 3.6 2026/04/13 - 2026/04/19：多 Agent 落地，管理员维护前端完成美化与集中化

这是项目从“完整交易平台”走向“AI 辅助平台”的关键一周。直接证据包括：

- `backend/src/main/java/com/campus/trade/config/AiConfig.java`
- `backend/src/main/java/com/campus/trade/service/DeepSeekChatService.java`
- `backend/src/main/java/com/campus/trade/service/PublishAssistantService.java`
- `backend/src/main/java/com/campus/trade/service/SupportAssistantService.java`
- `backend/src/main/java/com/campus/trade/service/SupportAutoReplyService.java`
- `backend/src/main/java/com/campus/trade/service/AuditAssistantService.java`
- `backend/src/main/java/com/campus/trade/controller/AiController.java`
- `frontend/src/pages/PublishPage.jsx`
- `frontend/src/pages/SupportPage.jsx`
- `frontend/src/pages/AdminPage.jsx`
- `frontend/src/App.css`

这一周的重点不是“做一个全能聊天机器人”，而是按业务场景拆成多个窄而专的助手。

### 3.6.1 发布助手落地

发布助手负责润色商品标题与描述，但它只做草稿优化，不做事实编造。

当前接口：

- `/api/ai/publish-assistant/draft`

当前能力：

- 优化标题
- 优化文案
- 提示缺失信息
- 提示风险点
- 给出改进建议

并且已经按照当前业务要求，强调描述中尽量说明：

- 大概是什么
- 价格多少
- 内容大概是什么
- 缺哪些具体信息

### 3.6.2 AI 客服助手与自动回复落地

客服 AI 被拆成两层：

- 管理员使用的“客服回复草稿助手”
- 面向普通用户的“客服自动回复”

对应实现：

- `SupportAssistantService`
- `SupportAiReplyComposer`
- `SupportAutoReplyService`

这一设计的关键点是：

- AI 读的是受控会话上下文，不是自由查库。
- AI 可以起草回复、自动安抚、提示补充信息。
- AI 不能承诺已经退款、已经封禁、已经处理完成。
- 高风险动作仍然只能由人工管理员确认执行。
- 自动回复服务会在需要时创建 `ai_support_bot` 管理员账号，并在回包后同步更新未读数和 SSE 推送。

### 3.6.3 审核助手落地

新增两个审核助手接口：

- `/api/ai/audit-assistant/product`
- `/api/ai/audit-assistant/report`

它们只做建议，不自动审批：

- 商品审核建议
- 举报审核建议

这样就符合“agent 只提议，不直接执行高风险动作”的设计原则。

### 3.6.4 客服实时能力与阅读状态修正

这一阶段 `SupportPage` 和 `SupportService`、`SupportRealtimeService` 已经形成完整闭环：

- SSE 实时推送新消息与会话更新
- 区分管理员频道和用户频道
- 会话未读数双边维护
- 只给“自己的消息”显示“对方已读”

这使得客服页面不再需要频繁整页刷新，而是逐步转向事件驱动式刷新。

### 3.6.5 管理员维护前端完成集中化与美化

`frontend/src/pages/AdminPage.jsx` 和 `frontend/src/App.css` 的完善，使管理员页不再只是一个表格式后台，而是一个聚合运营、数据库、审核、导入、公告、维护动作的工作台。

管理员页当前已经集中承载：

- 仪表盘概览
- Oracle 数据库对象展示
- 用户管理
- 商品审核
- 订单管理
- 举报管理
- 统计分析
- 分类维护
- 批量导入
- 公告维护
- AI 审核建议

同时，这一阶段也补上了多组服务层测试，典型包括：

- `PublishAssistantServiceTest`
- `SupportAssistantServiceTest`
- `SupportServiceTest`
- `SupportAutoReplyServiceTest`
- `AuditAssistantServiceTest`

---

## 4. 当前项目已覆盖的全部功能

### 4.1 用户侧功能

- 注册、登录、JWT 会话维持
- 首页浏览商品
- 关键词搜索、分类筛选、排序
- 发布出售商品
- 发布求购信息
- 上传商品图片
- 查看商品详情
- 下单、取消、完成订单
- 查看订单状态
- 评价商品
- 举报商品
- 站内通知接收
- 与卖家聊天
- 发送商品卡片
- 发送议价卡片
- 联系客服
- 使用 AI 发布助手润色文案

### 4.2 管理员功能

- 用户列表与角色管理
- 商品审核与状态维护
- 订单状态维护
- 举报处理
- 交易数据统计
- Oracle 对象状态查看
- 物化视图刷新
- 分类增删改与批量导入
- 商品批量导入
- 公告发布、置顶、生效与删除
- 客服会话处理
- 使用 AI 客服草稿助手
- 使用 AI 商品审核助手
- 使用 AI 举报审核助手

### 4.3 AI Agent 功能

当前仓库中已经落地的 agent 不是“一个大而全的万能机器人”，而是多个受控助手：

- 发布助手
- 客服助手
- 客服自动回复助手
- 商品审核助手
- 举报审核助手

这些 agent 的共同特征是：

- 只读受控上下文
- 不直连数据库
- 不自由执行 SQL
- 不直接改业务状态
- 输出 JSON，便于前后端稳定解析
- 高风险动作仍然由人工确认

### 4.4 当前尚未完全落地的方向

仓库中已经出现了 `DEEPSEEK_AI_ANALYTICS_PLAN.md`，说明后续还考虑过：

- 夜间总结
- 经营分析
- 异步队列任务
- 更完整的内部分析型 agent

但从当前代码来看，已经正式落地并可用的，仍然是“受控同步助手 + 客服自动回复 + 管理员辅助决策”这一层。

---

## 5. 数据库对象完整说明

## 5.1 数据表

当前总 schema 中共有 `17` 张核心表：

| 表名 | 作用 |
| --- | --- |
| `USER_INFO` | 用户主表，保存账号、联系方式、角色 |
| `CATEGORY` | 商品分类 |
| `PRODUCT` | 统一挂牌表，同时承载出售与求购 |
| `ORDERS` | 订单主表 |
| `ORDER_ITEM` | 订单明细 |
| `REVIEW` | 评价表，含多维评分 |
| `REPORT` | 举报表 |
| `USER_SESSION` | 登录会话与令牌状态 |
| `PRODUCT_AUDIT_LOG` | 商品审核日志 |
| `ORDER_STATUS_LOG` | 订单状态流转日志 |
| `CHAT_CONVERSATION` | 买卖双方商品会话 |
| `CHAT_MESSAGE` | 商品聊天消息与议价消息 |
| `SUPPORT_CONVERSATION` | 客服会话 |
| `SUPPORT_MESSAGE` | 客服消息 |
| `SYSTEM_NOTICE` | 平台公告 |
| `USER_NOTIFICATION` | 用户站内通知 |
| `BUSINESS_AUDIT_LOG` | 数据库级业务审计日志 |

这里最值得强调的一点是：`PRODUCT` 不再只是传统意义上的“商品表”，而是通过 `LISTING_TYPE` 同时承载出售和求购，这是项目数据库设计上的一次明显升级。

## 5.2 数据库用户

当前项目已经把数据库用户做了明确分层，而不是继续沿用最早 `doc.md` 里的 `system/123456` 方案。

当前脚本中体现的用户有：

- `CAMPUS_TRADE_APP`
- `CAMPUS_TRADE_RUNTIME`
- `CAMPUS_TRADE_READONLY`
- `CAMPUS_TRADE_AUDITOR`

并且当前应用默认连接用户也已经切换为：

```yaml
spring:
  datasource:
    username: ${DB_USERNAME:campus_trade_app}
```

这说明项目已经从“教学演示式连接”升级为“应用专用 schema 连接”。

## 5.3 表空间

当前脚本中明确使用了分离式表空间：

- 数据表空间：`CAMPUS_TRADE_DATA`
- 索引表空间：`CAMPUS_TRADE_IDX`
- 大对象表空间：`CAMPUS_TRADE_LOB`
- 临时表空间：`TEMP`

这样做的好处是：

- 数据和索引分开布局，更适合后续维护。
- 大对象单独落在 LOB 表空间，便于图片和长文本管理。
- 更贴近真实 Oracle 工程实践。

## 5.4 主键

当前 17 张表都定义了显式主键，典型如：

- `PK_USER_INFO`
- `PK_CATEGORY`
- `PK_PRODUCT`
- `PK_ORDERS`
- `PK_ORDER_ITEM`
- `PK_REVIEW`
- `PK_REPORT`
- `PK_SUPPORT_CONVERSATION`
- `PK_SUPPORT_MESSAGE`
- `PK_BUSINESS_AUDIT_LOG`

主键统一配合序列和 `before insert` 触发器完成 ID 自动填充，避免应用层手工分配编号。

## 5.5 外键

当前数据库已经形成清晰的业务引用链。比较关键的外键包括：

- `FK_PRODUCT_SELLER`：`PRODUCT.SELLER_ID -> USER_INFO.USER_ID`
- `FK_PRODUCT_CATEGORY`：`PRODUCT.CATEGORY_ID -> CATEGORY.CATEGORY_ID`
- `FK_ORDERS_BUYER`：`ORDERS.BUYER_ID -> USER_INFO.USER_ID`
- `FK_ORDER_ITEM_ORDER`：`ORDER_ITEM.ORDER_ID -> ORDERS.ORDER_ID`
- `FK_ORDER_ITEM_PRODUCT`：`ORDER_ITEM.PRODUCT_ID -> PRODUCT.PRODUCT_ID`
- `FK_REVIEW_USER`、`FK_REVIEW_PRODUCT`
- `FK_REPORT_USER`、`FK_REPORT_PRODUCT`
- `FK_CHAT_CONV_PRODUCT`、`FK_CHAT_CONV_BUYER`、`FK_CHAT_CONV_SELLER`
- `FK_CHAT_MSG_CONVERSATION`、`FK_CHAT_MSG_SENDER`
- `FK_SUPPORT_CONV_USER`
- `FK_SUPPORT_MSG_CONVERSATION`、`FK_SUPPORT_MSG_SENDER`
- `FK_NOTICE_USER`
- `FK_USER_NOTIFICATION_USER`

这些外键保证了平台不是“前端能看起来跑通”，而是从数据库层就保证引用关系完整。

## 5.6 唯一约束与检查约束

虽然题目重点是主键和外键，但当前数据库真正有价值的地方，是补充了大量唯一约束和检查约束。

典型唯一约束：

- `UK_USER_INFO_USERNAME`
- `UK_CATEGORY_NAME`
- `UK_REVIEW_USER_PRODUCT`
- `UK_CHAT_CONV_PRODUCT_BUYER`
- `UK_SUPPORT_CONV_USER`
- `UK_USER_SESSION_TOKEN`

典型检查约束：

- `CK_USER_ROLE`
- `CK_PRODUCT_STATUS`
- `CK_PRODUCT_LISTING_TYPE`
- `CK_PRODUCT_QTY_BALANCE`
- `CK_PRODUCT_LISTING_INVENTORY`
- `CK_ORDER_STATUS`
- `CK_REVIEW_RATING`
- `CK_REPORT_STATUS`
- `CK_CHAT_MSG_TYPE`
- `CK_CHAT_MSG_OFFER_STATUS`
- `CK_SUPPORT_MSG_READ`
- `CK_NOTICE_STATUS`
- `CK_BUSINESS_AUDIT_ACTION`

这些约束让很多业务规则直接落在数据库层，而不是只依赖 Java 代码口头约束。

## 5.7 索引

当前 `sql/oracle11g_schema.sql` 中共创建了 `29` 个索引。

这些索引大致分为几类：

- 商品查询索引：
  - `IDX_PRODUCT_NAME`
  - `IDX_PRODUCT_STATUS`
  - `IDX_PRODUCT_SELLER_CREATE`
  - `IDX_PRODUCT_CATEGORY_STATUS`
  - `IDX_PRODUCT_STATUS_LISTING`
- 订单检索索引：
  - `IDX_ORDER_BUYER`
  - `IDX_ORDER_STATUS`
  - `IDX_ORDER_STATUS_EXPIRE`
  - `IDX_ORDER_ITEM_ORDER`
  - `IDX_ORDER_ITEM_PRODUCT`
- 评价举报索引：
  - `IDX_REVIEW_PRODUCT_TIME`
  - `IDX_REPORT_STATUS`
  - `IDX_REPORT_PRODUCT_STATUS_TIME`
  - `IDX_REPORT_REPORTER_PRODUCT`
- 聊天客服索引：
  - `IDX_CHAT_CONV_BUYER`
  - `IDX_CHAT_CONV_SELLER`
  - `IDX_CHAT_MSG_CONV`
  - `IDX_SUPPORT_CONV_USER`
  - `IDX_SUPPORT_CONV_LAST_MESSAGE`
  - `IDX_SUPPORT_MSG_CONV`
- 通知与审计索引：
  - `IDX_NOTICE_STATUS`
  - `IDX_USER_NOTIFICATION_USER`
  - `IDX_BUSINESS_AUDIT_ENTITY`
  - `IDX_BUSINESS_AUDIT_TIME`
- 物化视图索引：
  - `IDX_MV_USER_TRADE_AMOUNT`

并且 schema 脚本还额外做了一次索引表空间重建，确保普通索引尽量集中落在 `CAMPUS_TRADE_IDX`。

## 5.8 视图

当前普通视图有：

- `HOT_PRODUCTS`

作用是统计热门商品销量，用于后台排行和分析展示。

## 5.9 序列

当前共有 `17` 个序列，对应 17 张主表，典型包括：

- `USER_SEQ`
- `CATEGORY_SEQ`
- `PRODUCT_SEQ`
- `ORDER_SEQ`
- `ORDER_ITEM_SEQ`
- `REVIEW_SEQ`
- `REPORT_SEQ`
- `SESSION_SEQ`
- `CHAT_CONVERSATION_SEQ`
- `CHAT_MESSAGE_SEQ`
- `SUPPORT_CONVERSATION_SEQ`
- `SUPPORT_MESSAGE_SEQ`
- `NOTICE_SEQ`
- `USER_NOTIFICATION_SEQ`
- `BUSINESS_AUDIT_LOG_SEQ`

这一点完整体现了 Oracle 序列的使用要求，而不是依赖数据库自增列。

## 5.10 触发器

当前共有 `23` 个触发器。

大致可以分为两类：

第一类是 ID 与状态辅助触发器：

- `TRG_USER_INFO_ID`
- `TRG_CATEGORY_ID`
- `TRG_PRODUCT_ID`
- `TRG_ORDERS_ID`
- `TRG_ORDER_ITEM_ID`
- `TRG_REVIEW_ID`
- `TRG_REPORT_ID`
- `TRG_SESSION_ID`
- `TRG_CHAT_CONVERSATION_ID`
- `TRG_CHAT_MESSAGE_ID`
- `TRG_SUPPORT_CONVERSATION_ID`
- `TRG_SUPPORT_MESSAGE_ID`
- `TRG_NOTICE_ID`
- `TRG_USER_NOTIFICATION_ID`
- `TRG_BUSINESS_AUDIT_LOG_ID`

第二类是业务行为触发器：

- `TRG_NOTICE_TOUCH`
- `TRG_USER_NTF_READ_TIME`
- `TRG_AUDIT_USER_INFO`
- `TRG_AUDIT_PRODUCT`
- `TRG_AUDIT_ORDERS`
- `TRG_AUDIT_SYSTEM_NOTICE`

这些触发器既承担主键生成，也承担审计留痕和字段自动维护。

## 5.11 过程

当前共有 `3` 个过程：

- `WRITE_BUSINESS_AUDIT_LOG`
- `USER_TOTAL_TRADE`
- `REFRESH_USER_TRADE_SNAPSHOT`

它们分别承担：

- 写审计日志
- 统计用户交易总额
- 刷新物化视图快照

## 5.12 函数

当前共有 `2` 个函数：

- `FN_AUDIT_ESCAPE`
- `FN_PRODUCT_AVAILABLE_QTY`

其中：

- `FN_AUDIT_ESCAPE` 用于把审计日志里的字符串安全转义成 JSON 片段。
- `FN_PRODUCT_AVAILABLE_QTY` 用于统一计算可售库存，减少应用层重复算库存。

## 5.13 物化视图与调度任务

当前已使用：

- 物化视图：`MV_USER_TRADE_SNAPSHOT`
- 调度任务：`JOB_REFRESH_TRADE_SNAPSHOT`

调度任务按 `FREQ=MINUTELY;INTERVAL=10` 刷新，说明这个项目不是只停留在基础事务库，而是已经引入定时快照思想来支撑分析视图。

## 5.14 大对象

当前数据库明确使用了大对象类型，并且单独落在 `CAMPUS_TRADE_LOB`：

- `PRODUCT.PRODUCT_IMAGE`：`BLOB`
- `SYSTEM_NOTICE.CONTENT`：`CLOB`
- `BUSINESS_AUDIT_LOG.OLD_DATA`：`CLOB`
- `BUSINESS_AUDIT_LOG.NEW_DATA`：`CLOB`

这部分非常适合在答辩或设计说明中单独强调，因为它比简单的 `VARCHAR2` 更能体现 Oracle 对象的使用深度。

---

## 6. 关键代码与创新点

## 6.1 AI 只走后端受控上下文，不直连数据库

当前 DeepSeek 的统一调用封装在：

- `backend/src/main/java/com/campus/trade/service/DeepSeekChatService.java`

核心特点：

- API Key 只保存在后端配置里
- 统一调用 `/chat/completions`
- 强制 `json_object` 输出
- 空内容自动重试
- 错误统一转换为业务异常

代表代码如下：

```java
ChatCompletionRequest payload = new ChatCompletionRequest(
    settings.model(),
    List.of(
        new ChatMessage("system", systemPrompt),
        new ChatMessage("user", userPrompt)
    ),
    new ResponseFormat("json_object"),
    settings.temperature(),
    settings.maxTokens()
);
```

这段代码体现的不是“接了一个大模型”这么简单，而是：平台把模型输出限定为结构化 JSON，方便不同 agent 稳定接入。

## 6.2 多 Agent 是按业务拆分的，不是一个万能机器人

AI 入口在：

- `backend/src/main/java/com/campus/trade/controller/AiController.java`

当前接口非常清晰：

```java
@PostMapping("/publish-assistant/draft")
@PostMapping("/support-assistant/reply")
@PostMapping("/audit-assistant/product")
@PostMapping("/audit-assistant/report")
```

这正对应了项目已经落地的 4 类同步助手：

- 发布助手
- 客服草稿助手
- 商品审核助手
- 举报审核助手

它们并不共享一个“全能对话脑”，而是各自只处理自己那一类受控任务。

## 6.3 库存约束同时落在数据库和服务层

数据库层直接做了库存平衡约束：

```sql
CONSTRAINT CK_PRODUCT_QTY_BALANCE CHECK (
    SOLD_QUANTITY + RESERVED_QUANTITY <= TOTAL_QUANTITY
)
```

Java 服务层又继续做了防御性校验与快照计算，代表代码在 `ProductService`：

```java
private InventorySnapshot snapshot(Product product) {
    int totalQuantity = Math.max(quantity(product.getTotalQuantity()), 1);
    int soldQuantity = Math.max(quantity(product.getSoldQuantity()), 0);
    int reservedLimit = Math.max(totalQuantity - soldQuantity, 0);
    int reservedQuantity = Math.max(quantity(product.getReservedQuantity()), 0);
    if (reservedQuantity > reservedLimit) {
        reservedQuantity = reservedLimit;
    }
    int availableQuantity = Math.max(totalQuantity - soldQuantity - reservedQuantity, 0);
    return new InventorySnapshot(totalQuantity, soldQuantity, reservedQuantity, availableQuantity, totalQuantity == 1);
}
```

这是一种很有价值的“数据库约束 + 服务层保护”双保险设计。

## 6.4 Oracle 数据库就是业务真相源

`OracleAnalyticsService` 明确在运行时直接使用 Oracle 的视图、过程、函数和物化视图：

```java
SELECT PRODUCT_ID, PRODUCT_NAME, SALES
FROM HOT_PRODUCTS

SELECT FN_PRODUCT_AVAILABLE_QTY(?) FROM DUAL

jdbcTemplate.execute("BEGIN REFRESH_USER_TRADE_SNAPSHOT; END;");
```

这说明很多关键数据不是在 Java 内存里重复维护的，而是以 Oracle 对象为真相源。

## 6.5 启动时自动校验数据库对象

`OracleSchemaValidator` 是这个项目非常值得强调的一个点。

它会在启动时检查：

- 表和列
- 索引
- 序列
- 触发器
- 主键、外键、唯一约束、检查约束
- 视图
- 过程
- 函数
- 物化视图
- 调度任务
- 数据库用户
- 授权
- LOB 表空间

代表代码如下：

```java
validateObject("HOT_PRODUCTS", "VIEW");
validateObject("USER_TOTAL_TRADE", "PROCEDURE");
validateObject("FN_PRODUCT_AVAILABLE_QTY", "FUNCTION");
validateMaterializedView("MV_USER_TRADE_SNAPSHOT");
validateSchedulerJob("JOB_REFRESH_TRADE_SNAPSHOT");
```

这让数据库设计不再只是“文档里说有”，而是“程序启动时真的会核对你有没有”。

## 6.6 审计日志不是普通文本，而是结构化 CLOB 留痕

当前数据库过程：

```sql
CREATE OR REPLACE PROCEDURE write_business_audit_log(
    p_entity_type IN VARCHAR2,
    p_entity_key IN VARCHAR2,
    p_action_type IN VARCHAR2,
    p_old_data IN CLOB,
    p_new_data IN CLOB,
    p_remark IN VARCHAR2 DEFAULT NULL
)
```

配合 `TRG_AUDIT_PRODUCT` 等触发器，会把修改前后数据组织成 JSON 后写入 `BUSINESS_AUDIT_LOG`。

这比“只记一条操作说明文本”更强，因为：

- 能看见变更前后
- 能看到数据库用户、模块名、客户端标识
- 能形成后续审计基础

## 6.7 客服实时推送采用 SSE，而不是不停轮询整页

`SupportRealtimeService` 通过不同频道区分管理员和普通用户：

```java
private static final String ADMIN_CHANNEL = "support-admin";

sendToChannel(channelForUser(conversation.getUser().getUserId()), payload);
sendToChannel(ADMIN_CHANNEL, payload);
```

前端 `SupportPage.jsx` 再通过 `EventSource` 订阅：

```javascript
const stream = new EventSource(`${baseUrl}/support/stream?token=${encodeURIComponent(token)}`)
```

这套设计解决的是客服页“消息不能及时看到、页面总刷新”的典型问题。

## 6.8 管理员页不仅能看业务数据，还能看 Oracle 真实对象

`OracleFeatureService` 会实时查询：

- `USER_TABLES`
- `USER_CONSTRAINTS`
- `USER_INDEXES`
- `USER_VIEWS`
- `USER_SEQUENCES`
- `USER_TRIGGERS`
- `USER_OBJECTS`
- `USER_MVIEWS`
- `USER_SCHEDULER_JOBS`
- `USER_LOBS`
- `USER_TAB_PRIVS_MADE`

再通过 `AdminController` 暴露给管理员页。

这使得“数据库对象”不是停留在报告里，而是能在系统前端被直接看到和验证。

---

## 7. 结论

如果从整个仓库的演进角度看，这个项目大致经历了下面的路径：

1. 最开始只是一个基础校园二手卖货系统。
2. 随后加入库存、订单超时、通知，让交易闭环更真实。
3. 然后加入商品聊天、议价、信誉评分、求购模式，使平台从“卖货页面”升级为“交易平台”。
4. 接着通过 Oracle 表空间、专用用户、角色、审计日志、物化视图、调度任务，把数据库从“存数据”升级为“业务基础设施”。
5. 再加入客服系统、实时消息和管理员维护中心，让平台具备运营与服务能力。
6. 最终引入多个受控 DeepSeek 助手，把 AI 放在发布、客服、审核这些具体场景中，而不是做成一个不可控的全能机器人。

因此，当前仓库已经完整覆盖了：

- 业务功能的逐步演进
- 数据库对象的系统化体现
- 前后端与 Oracle 的深度联动
- 多 agent 的受控接入

后续如果继续迭代，最自然的下一步会是：

- 把部分 AI 审核和摘要任务进一步拆成真正的异步队列任务
- 扩展经营分析与夜间总结
- 在不破坏“业务真相源仍在后端”的前提下，继续增强 agent 协同能力

但就当前版本而言，项目已经从最初的 `doc.md` 草案，演进成了一个覆盖交易、沟通、审核、客服、统计、审计和 AI 辅助的完整校园交易平台。

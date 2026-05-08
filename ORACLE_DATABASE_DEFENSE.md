# Oracle 数据库答辩说明

## 1. 文档说明

本文档用于答辩时系统性说明本项目的 Oracle 11g 数据库设计与实现，覆盖以下评分点：

- 数据表
- 用户
- 表空间
- 主键、外键
- 索引
- 视图
- 序列
- 触发器
- 过程 / 函数
- 大对象

本文档基于当前项目代码与当前 Oracle 实例核对整理。

## 2. 数据库总体概况

### 2.1 数据库环境

- 数据库类型：Oracle 11g
- 当前连接用户：`SYSTEM`
- 默认表空间：`SYSTEM`
- 临时表空间：`TEMP`
- 当前账号状态：`OPEN`

### 2.2 当前业务对象规模

当前数据库中与项目直接对应的核心 Oracle 对象如下：

- 业务表：13 张
- 视图：1 个
- 序列：13 个
- 触发器：14 个
- 存储过程：1 个
- 独立函数：0 个
- 大对象字段：2 个

### 2.3 说明

当前项目在开发演示环境中直接使用 `SYSTEM` 用户和 `SYSTEM` 表空间创建对象，优点是部署简单、演示方便。  
如果用于正式生产环境，建议再拆分为：

- 独立业务 Schema 用户
- 独立业务表空间
- 独立索引表空间

这样更符合企业级数据库规范。

## 3. 数据表设计

本项目共使用 13 张核心业务表，分别承担用户、商品、订单、评价、举报、会话、审核日志、聊天、公告等功能。

### 3.1 表清单

| 表名 | 中文含义 | 作用 |
|---|---|---|
| `USER_INFO` | 用户信息表 | 保存平台业务用户信息、角色、注册时间 |
| `CATEGORY` | 分类表 | 保存商品分类 |
| `PRODUCT` | 商品表 | 保存商品主数据、图片、审核说明、状态 |
| `ORDERS` | 订单表 | 保存订单头信息 |
| `ORDER_ITEM` | 订单明细表 | 保存订单与商品明细关系 |
| `REVIEW` | 评价表 | 保存买家对商品的评价 |
| `REPORT` | 举报表 | 保存用户对商品的举报信息 |
| `USER_SESSION` | 用户会话表 | 保存登录会话、过期时间、客户端信息、IP |
| `PRODUCT_AUDIT_LOG` | 商品审核日志表 | 保存商品状态流转和审核历史 |
| `ORDER_STATUS_LOG` | 订单状态日志表 | 保存订单状态变化历史 |
| `CHAT_CONVERSATION` | 聊天会话表 | 保存买卖双方围绕商品建立的会话 |
| `CHAT_MESSAGE` | 聊天消息表 | 保存聊天消息、商品卡片快照、已读状态 |
| `SYSTEM_NOTICE` | 系统公告表 | 保存平台公告和维护通知 |

### 3.2 表设计特点

- 使用“主表 + 日志表”模式，保证核心业务和审计记录分离。
- 订单采用“订单头 + 订单明细”结构，符合数据库三范式设计。
- 聊天采用“会话表 + 消息表”结构，便于扩展未读数、最后消息、商品快照。
- 公告内容和商品图片分别使用大对象字段，适合存储非结构化内容。

## 4. 用户设计

这里的“用户”可以分成两层理解：

### 4.1 Oracle 数据库用户

当前数据库对象由 Oracle 用户 `SYSTEM` 持有。

| 用户名 | 默认表空间 | 临时表空间 | 说明 |
|---|---|---|---|
| `SYSTEM` | `SYSTEM` | `TEMP` | 当前开发演示环境使用的数据库用户 |

### 4.2 业务用户

系统中的业务用户并不是 Oracle 用户，而是存储在 `USER_INFO` 表中的平台用户。  
该表包含：

- `USER_ID`
- `USERNAME`
- `PASSWORD`
- `EMAIL`
- `PHONE`
- `REGISTER_TIME`
- `ROLE`

其中 `ROLE` 当前有两种取值：

- `USER`
- `ADMIN`

这说明数据库层把“平台角色”独立建模在业务表中，而不是绑定到 Oracle 账号权限上，这是一种更常见的应用系统设计。

## 5. 表空间

### 5.1 当前情况

当前项目对象均落在 `SYSTEM` 表空间。

涉及的核心表包括：

- `USER_INFO`
- `CATEGORY`
- `PRODUCT`
- `ORDERS`
- `ORDER_ITEM`
- `REVIEW`
- `REPORT`
- `USER_SESSION`
- `PRODUCT_AUDIT_LOG`
- `ORDER_STATUS_LOG`
- `CHAT_CONVERSATION`
- `CHAT_MESSAGE`
- `SYSTEM_NOTICE`

这些表在当前实例中查询结果的 `TABLESPACE_NAME` 均为 `SYSTEM`。

### 5.2 答辩建议说法

答辩时可以这样表述：

> 本项目在课程设计和本地演示阶段，为了简化部署，使用了 Oracle 自带的 `SYSTEM` 用户和 `SYSTEM` 表空间来承载业务对象。  
> 如果在真实生产环境部署，我会进一步创建独立业务用户和独立业务表空间，避免和系统对象混放。

## 6. 主键与外键设计

### 6.1 主键设计

13 张表全部都设置了主键，保证每条记录唯一可识别。

| 表名 | 主键字段 |
|---|---|
| `USER_INFO` | `USER_ID` |
| `CATEGORY` | `CATEGORY_ID` |
| `PRODUCT` | `PRODUCT_ID` |
| `ORDERS` | `ORDER_ID` |
| `ORDER_ITEM` | `ITEM_ID` |
| `REVIEW` | `REVIEW_ID` |
| `REPORT` | `REPORT_ID` |
| `USER_SESSION` | `SESSION_ID` |
| `PRODUCT_AUDIT_LOG` | `LOG_ID` |
| `ORDER_STATUS_LOG` | `LOG_ID` |
| `CHAT_CONVERSATION` | `CONVERSATION_ID` |
| `CHAT_MESSAGE` | `MESSAGE_ID` |
| `SYSTEM_NOTICE` | `NOTICE_ID` |

### 6.2 外键设计

本项目大量使用外键保证数据引用完整性。

#### 商品相关

- `PRODUCT.SELLER_ID -> USER_INFO.USER_ID`
- `PRODUCT.CATEGORY_ID -> CATEGORY.CATEGORY_ID`

#### 订单相关

- `ORDERS.BUYER_ID -> USER_INFO.USER_ID`
- `ORDER_ITEM.ORDER_ID -> ORDERS.ORDER_ID`
- `ORDER_ITEM.PRODUCT_ID -> PRODUCT.PRODUCT_ID`
- `ORDER_STATUS_LOG.ORDER_ID -> ORDERS.ORDER_ID`
- `ORDER_STATUS_LOG.OPERATOR_ID -> USER_INFO.USER_ID`

#### 评价与举报

- `REVIEW.USER_ID -> USER_INFO.USER_ID`
- `REVIEW.PRODUCT_ID -> PRODUCT.PRODUCT_ID`
- `REPORT.REPORTER_ID -> USER_INFO.USER_ID`
- `REPORT.PRODUCT_ID -> PRODUCT.PRODUCT_ID`

#### 会话与审核日志

- `USER_SESSION.USER_ID -> USER_INFO.USER_ID`
- `PRODUCT_AUDIT_LOG.PRODUCT_ID -> PRODUCT.PRODUCT_ID`
- `PRODUCT_AUDIT_LOG.OPERATOR_ID -> USER_INFO.USER_ID`

#### 聊天模块

- `CHAT_CONVERSATION.PRODUCT_ID -> PRODUCT.PRODUCT_ID`
- `CHAT_CONVERSATION.BUYER_ID -> USER_INFO.USER_ID`
- `CHAT_CONVERSATION.SELLER_ID -> USER_INFO.USER_ID`
- `CHAT_CONVERSATION.LAST_SENDER_ID -> USER_INFO.USER_ID`
- `CHAT_MESSAGE.CONVERSATION_ID -> CHAT_CONVERSATION.CONVERSATION_ID`
- `CHAT_MESSAGE.SENDER_ID -> USER_INFO.USER_ID`

#### 公告模块

- `SYSTEM_NOTICE.CREATED_BY -> USER_INFO.USER_ID`

### 6.3 唯一约束设计

除了主键外，本项目还使用了若干唯一约束：

- `USER_INFO.USERNAME` 唯一
- `CATEGORY.CATEGORY_NAME` 唯一
- `USER_SESSION.TOKEN` 唯一
- `REVIEW(USER_ID, PRODUCT_ID)` 唯一
- `CHAT_CONVERSATION(PRODUCT_ID, BUYER_ID, SELLER_ID)` 唯一

这保证了：

- 用户名不能重复
- 分类名不能重复
- 同一商品同一用户不能重复评价
- 同一买家和卖家围绕同一商品只保留一条会话

## 7. 索引设计

### 7.1 手工创建的业务索引

本项目显式创建了以下业务索引：

| 索引名 | 作用对象 | 作用说明 |
|---|---|---|
| `IDX_PRODUCT_NAME` | `PRODUCT(PRODUCT_NAME)` | 提升商品名称检索效率 |
| `IDX_PRODUCT_STATUS` | `PRODUCT(STATUS)` | 提升按状态筛选商品效率 |
| `IDX_ORDER_BUYER` | `ORDERS(BUYER_ID)` | 提升按买家查订单效率 |
| `IDX_ORDER_STATUS` | `ORDERS(ORDER_STATUS)` | 提升按订单状态筛选效率 |
| `IDX_REPORT_STATUS` | `REPORT(STATUS)` | 提升举报状态查询效率 |
| `IDX_SESSION_USER` | `USER_SESSION(USER_ID)` | 提升用户会话查询效率 |
| `IDX_SESSION_STATUS` | `USER_SESSION(STATUS)` | 提升会话状态统计效率 |
| `IDX_PRODUCT_AUDIT_PRODUCT` | `PRODUCT_AUDIT_LOG(PRODUCT_ID)` | 提升商品审核日志查询效率 |
| `IDX_ORDER_LOG_ORDER` | `ORDER_STATUS_LOG(ORDER_ID)` | 提升订单日志查询效率 |
| `IDX_CHAT_CONV_BUYER` | `CHAT_CONVERSATION(BUYER_ID, LAST_MESSAGE_TIME)` | 提升买家会话列表查询效率 |
| `IDX_CHAT_CONV_SELLER` | `CHAT_CONVERSATION(SELLER_ID, LAST_MESSAGE_TIME)` | 提升卖家会话列表查询效率 |
| `IDX_CHAT_MSG_CONV` | `CHAT_MESSAGE(CONVERSATION_ID, CREATE_TIME)` | 提升消息时间序列查询效率 |
| `IDX_NOTICE_STATUS` | `SYSTEM_NOTICE(NOTICE_STATUS, PINNED)` | 提升公告按状态和置顶排序查询效率 |

### 7.2 系统自动索引

Oracle 还会自动为以下约束生成索引：

- 主键约束索引
- 唯一约束索引
- LOB 字段对应的系统索引

例如：

- `UK_REVIEW_USER_PRODUCT`
- `UK_CHAT_CONV_PRODUCT_BUYER`
- `SYS_IL...` 形式的 LOB 索引

### 7.3 答辩可强调的点

答辩时可以强调：

> 索引并不是越多越好，而是要围绕高频查询建立。  
> 本项目索引主要围绕商品检索、订单筛选、举报状态、会话列表、日志查询和公告排序这些高频场景设计。

## 8. 视图设计

### 8.1 视图名称

- `HOT_PRODUCTS`

### 8.2 视图作用

该视图用于统计热门商品销量，供后台排行榜和统计分析直接使用。

### 8.3 视图定义核心逻辑

```sql
CREATE OR REPLACE VIEW HOT_PRODUCTS AS
SELECT P.PRODUCT_ID,
       P.PRODUCT_NAME,
       COUNT(OI.ITEM_ID) AS SALES
FROM PRODUCT P
LEFT JOIN ORDER_ITEM OI
ON P.PRODUCT_ID = OI.PRODUCT_ID
GROUP BY P.PRODUCT_ID, P.PRODUCT_NAME;
```

### 8.4 设计意义

- 把常用统计 SQL 封装成数据库视图
- 提高后台统计查询复用度
- 让 Java 业务层直接读取视图即可

## 9. 序列设计

### 9.1 序列清单

本项目共使用 13 个序列，为各表主键自动赋值。

| 序列名 | 对应表 |
|---|---|
| `USER_SEQ` | `USER_INFO` |
| `CATEGORY_SEQ` | `CATEGORY` |
| `PRODUCT_SEQ` | `PRODUCT` |
| `ORDER_SEQ` | `ORDERS` |
| `ORDER_ITEM_SEQ` | `ORDER_ITEM` |
| `REVIEW_SEQ` | `REVIEW` |
| `REPORT_SEQ` | `REPORT` |
| `SESSION_SEQ` | `USER_SESSION` |
| `PRODUCT_AUDIT_LOG_SEQ` | `PRODUCT_AUDIT_LOG` |
| `ORDER_STATUS_LOG_SEQ` | `ORDER_STATUS_LOG` |
| `CHAT_CONVERSATION_SEQ` | `CHAT_CONVERSATION` |
| `CHAT_MESSAGE_SEQ` | `CHAT_MESSAGE` |
| `NOTICE_SEQ` | `SYSTEM_NOTICE` |

### 9.2 序列特点

- `MIN_VALUE = 1`
- `INCREMENT BY = 1`
- `CACHE_SIZE = 0`

这说明当前序列配置以“简单、稳定、易演示”为主。

## 10. 触发器设计

### 10.1 主键自增触发器

本项目为所有主键表设计了 `BEFORE INSERT` 触发器，从对应序列中自动取值。

| 触发器名 | 作用表 | 作用 |
|---|---|---|
| `TRG_USER_INFO_ID` | `USER_INFO` | 主键自动赋值 |
| `TRG_CATEGORY_ID` | `CATEGORY` | 主键自动赋值 |
| `TRG_PRODUCT_ID` | `PRODUCT` | 主键自动赋值 |
| `TRG_ORDERS_ID` | `ORDERS` | 主键自动赋值 |
| `TRG_ORDER_ITEM_ID` | `ORDER_ITEM` | 主键自动赋值 |
| `TRG_REVIEW_ID` | `REVIEW` | 主键自动赋值 |
| `TRG_REPORT_ID` | `REPORT` | 主键自动赋值 |
| `TRG_SESSION_ID` | `USER_SESSION` | 主键自动赋值 |
| `TRG_PRODUCT_AUDIT_LOG_ID` | `PRODUCT_AUDIT_LOG` | 主键自动赋值 |
| `TRG_ORDER_STATUS_LOG_ID` | `ORDER_STATUS_LOG` | 主键自动赋值 |
| `TRG_CHAT_CONVERSATION_ID` | `CHAT_CONVERSATION` | 主键自动赋值 |
| `TRG_CHAT_MESSAGE_ID` | `CHAT_MESSAGE` | 主键自动赋值 |
| `TRG_NOTICE_ID` | `SYSTEM_NOTICE` | 主键自动赋值 |

### 10.2 业务触发器

除了主键触发器，本项目还有一个业务触发器：

| 触发器名 | 触发时机 | 业务作用 |
|---|---|---|
| `TRG_PRODUCT_SOLD` | `AFTER INSERT ON ORDER_ITEM` | 一旦订单明细插入，就自动把对应商品状态更新为“已售” |

### 10.3 业务触发器示例

```sql
CREATE OR REPLACE TRIGGER trg_product_sold
AFTER INSERT ON ORDER_ITEM
FOR EACH ROW
BEGIN
    UPDATE PRODUCT
    SET STATUS = UNISTR('\5DF2\552E')
    WHERE PRODUCT_ID = :NEW.PRODUCT_ID;
END;
```

### 10.4 答辩可强调的点

可以说明：

> 触发器一方面解决 Oracle 11g 没有 MySQL 那种自增字段的问题，另一方面把“下单后商品自动变为已售”这种业务规则下沉到数据库层，保证数据一致性。

## 11. 存储过程与函数

### 11.1 已实现的存储过程

当前数据库中已实现 1 个存储过程：

- `USER_TOTAL_TRADE`

### 11.2 功能说明

该过程根据用户 ID 统计该用户未取消订单的累计交易额，并通过 OUT 参数返回。

### 11.3 过程定义核心逻辑

```sql
PROCEDURE user_total_trade(
    uid IN NUMBER,
    total OUT NUMBER
)
IS
BEGIN
    SELECT NVL(SUM(TOTAL_PRICE), 0)
    INTO total
    FROM ORDERS
    WHERE BUYER_ID = uid
      AND ORDER_STATUS <> '已取消';
END;
```

### 11.4 函数情况

当前 Oracle Schema 中没有单独创建 `FUNCTION` 对象。

这点答辩时建议如实说明：

> 当前数据库层已经实现了存储过程 `USER_TOTAL_TRADE`，函数对象暂未单独创建。  
> 项目中的“函数型统计能力”主要通过“视图 + 存储过程 + Java Service”组合实现。  
> 如果后续扩展，也可以很容易把部分统计逻辑封装成 Oracle Function。

### 11.5 为什么这样设计也合理

- 课程设计重点通常是“是否会使用过程 / 函数思路”，不一定要求两者都大量使用
- 该项目已经通过：
  - 视图 `HOT_PRODUCTS`
  - 存储过程 `USER_TOTAL_TRADE`
  - 统计服务 `OracleAnalyticsService`
  
  实现了数据库端与业务端的协同

## 12. 大对象设计

### 12.1 BLOB

| 表名 | 字段名 | 类型 | 用途 |
|---|---|---|---|
| `PRODUCT` | `PRODUCT_IMAGE` | `BLOB` | 存储商品图片二进制内容 |

### 12.2 CLOB

| 表名 | 字段名 | 类型 | 用途 |
|---|---|---|---|
| `SYSTEM_NOTICE` | `CONTENT` | `CLOB` | 存储公告正文、维护通知等长文本内容 |

### 12.3 设计意义

- 商品图片适合用 `BLOB`
- 公告正文适合用 `CLOB`
- 说明数据库不仅能存结构化数据，也能存非结构化对象

这在答辩中是比较加分的点。

## 13. 数据完整性与约束设计

项目除了主键外键，还大量使用了 `CHECK` 约束来保证业务数据合法。

### 13.1 典型约束

- 用户角色约束：`ROLE IN ('USER', 'ADMIN')`
- 商品状态约束：待审核 / 在售 / 已售 / 下架 / 已驳回
- 订单状态约束：待支付 / 已支付 / 已完成 / 已取消
- 举报状态约束：待处理 / 已处理 / 已驳回
- 评分范围约束：`RATING BETWEEN 1 AND 5`
- 数量和价格必须大于 0
- 聊天参与双方不能相同
- 聊天未读数必须大于等于 0
- 公告置顶字段只能取 0 或 1

### 13.2 答辩可强调

> 本项目不是只建表，而是通过主键、外键、唯一约束、检查约束、触发器共同保证数据库层的数据正确性。

## 14. 项目数据库设计亮点

如果答辩老师问“你的数据库设计有什么亮点”，可以从下面几点回答：

### 14.1 从单表业务扩展为完整业务闭环

不仅有用户、商品、订单，还补充了：

- 评价
- 举报
- 会话
- 审核日志
- 订单日志
- 公告

这说明数据库已经覆盖一个完整二手交易平台的主业务流程。

### 14.2 审计与追踪能力强

通过：

- `PRODUCT_AUDIT_LOG`
- `ORDER_STATUS_LOG`
- `USER_SESSION`

项目具备过程可追踪性，而不是只保存最终结果。

### 14.3 支持统计分析

通过：

- 视图 `HOT_PRODUCTS`
- 存储过程 `USER_TOTAL_TRADE`
- 分类销量、交易排行等聚合查询

项目具备进一步做数据分析和 AI 经营分析的基础。

### 14.4 使用大对象增强实用性

- 商品图片使用 `BLOB`
- 公告正文使用 `CLOB`

数据库模型更贴近真实项目。

## 15. 答辩可直接复述的总结版

下面这段可以直接在答辩时说：

> 本项目后端数据库采用 Oracle 11g 实现，当前在开发演示环境中使用 `SYSTEM` 用户，默认表空间是 `SYSTEM`，临时表空间是 `TEMP`。  
> 数据库部分一共设计了 13 张核心业务表，分别覆盖用户、商品、订单、订单明细、评价、举报、用户会话、商品审核日志、订单状态日志、聊天会话、聊天消息和系统公告。  
> 在数据完整性方面，我为每张表设置了主键，并通过外键把用户、商品、订单、评价、举报、公告、聊天等模块关联起来；同时还设计了唯一约束和检查约束，例如用户名唯一、评价唯一、聊天会话唯一、商品状态约束、订单状态约束、评分范围约束等。  
> 在性能优化方面，我针对商品检索、订单筛选、举报状态、会话列表、日志查询、公告排序等高频场景建立了业务索引。  
> 在数据库对象方面，我实现了 1 个视图 `HOT_PRODUCTS` 用于热门商品统计，13 个序列用于主键生成，14 个触发器用于自动赋值和业务规则控制，其中 `TRG_PRODUCT_SOLD` 会在下单后自动把商品状态改成已售。  
> 在过程与函数方面，我实现了存储过程 `USER_TOTAL_TRADE` 来统计用户累计交易额。  
> 在大对象方面，我使用 `BLOB` 存储商品图片，使用 `CLOB` 存储公告内容。  
> 整体上，这个数据库不仅支持基础增删改查，也支持审计追踪、统计分析和后续 AI 经营分析扩展。

## 16. 一页式优秀标准对应表

| 评分点 | 本项目实现情况 |
|---|---|
| 数据表 | 已实现 13 张核心业务表 |
| 用户 | Oracle 用户 `SYSTEM`，业务用户存于 `USER_INFO` |
| 表空间 | 当前对象位于 `SYSTEM` 表空间，临时表空间为 `TEMP` |
| 主键、外键 | 全部核心表均有主键，并建立完整外键关系 |
| 索引 | 已建立 13 个业务索引，另有系统自动索引 |
| 视图 | 已实现 `HOT_PRODUCTS` 视图 |
| 序列 | 已实现 13 个主键序列 |
| 触发器 | 已实现 14 个触发器 |
| 过程 / 函数 | 已实现 1 个存储过程；暂未单独创建 Oracle 函数 |
| 大对象 | 已实现 `BLOB` 和 `CLOB` 两类大对象字段 |

## 17. 备注

如果答辩老师特别强调“函数”，你可以补一句：

> 当前项目在 Oracle 端重点实现的是存储过程，函数没有单独建对象，但数据库层已经具备函数式统计能力的基础。如果继续扩展，我会把部分统计结果封装成 Oracle Function，供 SQL 直接调用。


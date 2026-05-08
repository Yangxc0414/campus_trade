# Oracle 11g 答辩问答稿

更新时间：2026-04-20

## 1. 这份文档怎么用

这份文档不是单纯的数据库说明书，而是给答辩现场直接使用的“问答稿”。  
如果老师问“你们项目到底用了 Oracle 11g 的什么特性”，可以直接按第 2 节回答；  
如果老师继续追问“怎么实现的、实现了什么功能、为什么这样设计”，可以看第 3 节和第 4 节；  
如果需要现场演示，可以按第 5 节的顺序讲。

一句话定位本项目：

> 本项目不是只把数据存进 Oracle 11g，而是把 Oracle 11g 的表空间、独立用户与角色、序列加触发器、物化视图、调度任务、LOB、大量 PL/SQL 过程与函数、数据字典查询，真正接进了业务系统和运行时校验。

---

## 2. 最能体现 Oracle 11g 的 7 个点

| Oracle 11g 特性 | 项目中的落地对象 | 具体价值 |
| --- | --- | --- |
| 表空间分离 | `CAMPUS_TRADE_DATA`、`CAMPUS_TRADE_IDX`、`CAMPUS_TRADE_LOB` | 把表数据、索引、大对象分开存，便于管理和优化 |
| 独立 Schema 用户 + 角色授权 | `CAMPUS_TRADE_APP`、`CAMPUS_TRADE_RUNTIME`、`CAMPUS_TRADE_READONLY`、`CAMPUS_TRADE_AUDITOR` | 强化权限隔离，体现 Oracle 权限模型 |
| `SEQUENCE + TRIGGER` | `USER_SEQ`、`PRODUCT_SEQ` 等序列与 `TRG_*_ID` 触发器 | 适配 Oracle 11g 主键生成方式，避免应用层手动分配 ID |
| 物化视图 | `MV_USER_TRADE_SNAPSHOT` | 把用户交易统计快照预计算下来，适合管理后台分析 |
| 调度任务 | `JOB_REFRESH_TRADE_SNAPSHOT` | 用 `DBMS_SCHEDULER` 定时刷新统计结果 |
| LOB 管理 | `PRODUCT.PRODUCT_IMAGE`、`SYSTEM_NOTICE.CONTENT`、`BUSINESS_AUDIT_LOG.OLD_DATA/NEW_DATA` | 存图片、长公告、变更前后快照，并单独放入 LOB 表空间 |
| PL/SQL 与数据字典 | `user_total_trade`、`fn_product_available_qty`、`write_business_audit_log`、`USER_*`/`ALL_USERS` 查询 | 让 Oracle 对象参与业务计算、审计、运行时自检 |

老师如果只给你 30 秒回答，可以直接说：

> 我们项目最能体现 Oracle 11g 的地方，不是普通的数据表，而是表空间分离、独立数据库用户与角色、序列加触发器主键生成、物化视图、`DBMS_SCHEDULER` 定时任务、LOB 大对象管理，以及通过 Oracle 数据字典做运行时校验，这些都已经在项目代码和 SQL 脚本里真实落地了。

---

## 3. 每个 Oracle 11g 特性是怎么落地的

### 3.1 表空间分离：数据、索引、LOB 分开

#### 用了什么

- `CAMPUS_TRADE_DATA`
- `CAMPUS_TRADE_IDX`
- `CAMPUS_TRADE_LOB`

#### 实现在哪

- `sql/create_user_and_tablespace.sql`
- `sql/oracle11g_schema.sql`
- `sql/oracle11g_storage_layout.sql`

#### 实现了什么功能

- 业务表默认放在数据表空间中
- 普通索引集中放在索引表空间中
- 图片、长文本、审计前后快照这类大对象放在 LOB 表空间中

#### 答辩时可以这样说

> 这个项目不是把所有对象都丢进一个默认表空间，而是专门分成了数据表空间、索引表空间和 LOB 表空间。这样做更像企业级 Oracle 部署方式，管理、扩容、性能定位都会更清晰。

#### 老师追问“为什么这能体现 Oracle 11g”

可以答：

> 因为 Oracle 很强调存储层设计。我们不是只会建表，而是把不同类型对象按物理存储特性拆开管理。尤其是 LOB 独立表空间，在 Oracle 体系里是很典型、也很实用的设计。

---

### 3.2 独立数据库用户、角色与授权

#### 用了什么

- 用户：`CAMPUS_TRADE_APP`、`CAMPUS_TRADE_RUNTIME`、`CAMPUS_TRADE_READONLY`、`CAMPUS_TRADE_AUDITOR`
- 角色：`CAMPUS_TRADE_RUNTIME_ROLE`、`CAMPUS_TRADE_READONLY_ROLE`、`CAMPUS_TRADE_AUDIT_ROLE`

#### 实现在哪

- `sql/create_user_and_tablespace.sql`
- `backend/src/main/java/com/campus/trade/config/OracleSchemaValidator.java`
- `backend/src/main/java/com/campus/trade/service/OracleFeatureService.java`

#### 实现了什么功能

- 应用 schema 用户负责创建对象
- 运行用户只拿业务运行需要的权限
- 只读用户只能查数据和统计结果
- 审计用户只读审计日志
- 系统启动时还会检查当前连接用户是否是预期用户，避免直接用 `SYSTEM` 或 `SYS`

#### 答辩时可以这样说

> 我们没有把应用长期跑在 Oracle 超级账户上，而是设计了应用用户、运行用户、只读用户和审计用户，并结合角色做授权。这体现的是 Oracle 比较完整的安全模型，而不是开发阶段常见的“所有功能都用一个高权限账号”。

#### 老师追问“怎么证明不是写着玩的”

可以答：

> 后端里有 `OracleSchemaValidator`，启动时会查询 `USER_USERS`、`ALL_USERS`、`USER_TAB_PRIVS_MADE` 等数据字典，检查用户、角色、对象权限、默认表空间是否符合预期，不满足就直接报错。

---

### 3.3 序列加触发器：Oracle 11g 风格主键生成

#### 用了什么

- 序列：`USER_SEQ`、`PRODUCT_SEQ`、`ORDER_SEQ`、`CHAT_MESSAGE_SEQ` 等
- 触发器：`TRG_USER_INFO_ID`、`TRG_PRODUCT_ID`、`TRG_ORDERS_ID`、`TRG_CHAT_MESSAGE_ID` 等

#### 实现在哪

- `sql/oracle11g_schema.sql`

#### 实现了什么功能

- 插入新用户、新商品、新订单、新消息时，不需要前端或 Java 手动算 ID
- 在 `BEFORE INSERT` 触发器中自动取 `SEQUENCE.NEXTVAL`
- 保证 Oracle 11g 环境下主键生成稳定可控

#### 为什么这是 Oracle 11g 的典型做法

> Oracle 11g 没有后来版本那种更方便的 identity 列，所以最典型做法就是“序列 + 触发器”。这也是答辩时最容易体现“不是拿 MySQL 思路硬套 Oracle”的地方。

#### 老师追问“为什么不用应用层自己生成 ID”

可以答：

> 如果让应用层生成 ID，会把主键规则分散到多个接口。放在 Oracle 底层统一处理后，只要有插入动作，就一定按数据库规则生成主键，更稳，也更符合 Oracle 11g 的传统实现方式。

---

### 3.4 物化视图：把统计快照存下来

#### 用了什么

- 物化视图：`MV_USER_TRADE_SNAPSHOT`

#### 实现在哪

- `sql/oracle11g_schema.sql`
- `backend/src/main/java/com/campus/trade/service/OracleAnalyticsService.java`
- `backend/src/main/java/com/campus/trade/config/OracleSchemaValidator.java`

#### 实现了什么功能

- 统计每个用户的交易总额、买家订单数、已完成订单数、卖家订单数、发布商品数
- 管理后台可以直接读取这张快照做排行和分析
- 避免每次打开后台都对多张业务表做重聚合

#### 答辩时可以这样说

> 普通视图只是保存查询逻辑，不保存结果；物化视图会把结果预先存下来，所以更适合管理后台这种高频读、统计复杂的场景。我们用它来做用户交易快照，是 Oracle 11g 的一个亮点。

#### 老师追问“为什么不用普通视图”

可以答：

> 因为普通视图每次查询都要重新算，而我们的统计涉及订单、订单明细、商品、用户等多表聚合。用物化视图可以减少重复计算，把复杂统计变成读取快照。

---

### 3.5 `DBMS_SCHEDULER` 调度任务：自动刷新分析结果

#### 用了什么

- 过程：`REFRESH_USER_TRADE_SNAPSHOT`
- 任务：`JOB_REFRESH_TRADE_SNAPSHOT`
- 包：`DBMS_SCHEDULER`

#### 实现在哪

- `sql/oracle11g_schema.sql`
- `backend/src/main/java/com/campus/trade/service/OracleAnalyticsService.java`
- `backend/src/main/java/com/campus/trade/service/OracleFeatureService.java`

#### 实现了什么功能

- 可以手动执行 `BEGIN REFRESH_USER_TRADE_SNAPSHOT; END;`
- 也可以由 Oracle 调度器按周期自动刷新
- 让统计快照处于可持续更新状态，不依赖人工刷新

#### 答辩时可以这样说

> 我们不是只建了物化视图，还进一步用 `DBMS_SCHEDULER` 做了自动刷新任务，这样 Oracle 自己就能定时维护分析数据，体现了数据库端主动承担分析任务，而不只是被动存数据。

#### 老师追问“这和 Java 定时任务有什么区别”

可以答：

> Java 定时任务属于应用层；`DBMS_SCHEDULER` 属于数据库层。把刷新逻辑放在 Oracle 端，和物化视图更贴合，也更能体现 Oracle 11g 的数据库原生能力。

---

### 3.6 LOB 大对象：不仅存图片，还存长文本和审计快照

#### 用了什么

- `PRODUCT.PRODUCT_IMAGE BLOB`
- `SYSTEM_NOTICE.CONTENT CLOB`
- `BUSINESS_AUDIT_LOG.OLD_DATA CLOB`
- `BUSINESS_AUDIT_LOG.NEW_DATA CLOB`
- `DBMS_LOB.SUBSTR`

#### 实现在哪

- `sql/oracle11g_schema.sql`
- `sql/oracle11g_storage_layout.sql`
- `backend/src/main/java/com/campus/trade/service/OracleFeatureService.java`

#### 实现了什么功能

- 商品图片以二进制形式存入 Oracle
- 公告正文支持长文本
- 审计日志不仅记录“改了什么表”，还保留变更前和变更后的结构化文本快照
- 管理页面可通过 `DBMS_LOB.SUBSTR` 读取 CLOB 预览

#### 答辩时可以这样说

> 我们项目里的 LOB 不是只放了一个商品图片，而是同时用于图片、公告长文本和审计前后镜像。尤其审计日志前后快照放在 CLOB 中，再结合触发器自动写入，这一点很能体现 Oracle 在复杂业务留痕方面的能力。

#### 老师追问“为什么单独放 LOB 表空间”

可以答：

> 因为 LOB 和普通短字段的存储特性不同。把它们单独放进 `CAMPUS_TRADE_LOB`，便于存储管理，也能避免和普通业务表、索引挤在一起。

---

### 3.7 PL/SQL 过程、函数、触发器：让 Oracle 直接参与业务逻辑

#### 用了什么

- 过程：`USER_TOTAL_TRADE`
- 函数：`FN_PRODUCT_AVAILABLE_QTY`
- 过程：`WRITE_BUSINESS_AUDIT_LOG`
- 函数：`FN_AUDIT_ESCAPE`
- 触发器：`TRG_AUDIT_USER_INFO`、`TRG_AUDIT_PRODUCT`、`TRG_AUDIT_ORDERS`、`TRG_AUDIT_SYSTEM_NOTICE`

#### 实现在哪

- `sql/oracle11g_schema.sql`
- `backend/src/main/java/com/campus/trade/service/OracleAnalyticsService.java`

#### 实现了什么功能

- `USER_TOTAL_TRADE`：计算指定用户交易总额
- `FN_PRODUCT_AVAILABLE_QTY`：实时算商品可售数量
- `WRITE_BUSINESS_AUDIT_LOG`：统一写业务审计日志
- 审计触发器：在用户、商品、订单、公告变更时自动留痕

#### 答辩时可以这样说

> 我们没有把所有计算都写死在 Java 里，而是把一部分比较适合数据库层的逻辑下沉到 Oracle，用 PL/SQL 过程、函数、触发器封装。这样既能复用，也能保证只要数据被改动，审计逻辑就一定触发。

#### 老师追问“为什么审计要放到触发器里”

可以答：

> 因为如果只写在应用层，一旦以后新增接口、脚本、后台工具，就可能漏记日志。放在 Oracle 触发器里，只要底层表发生变化，就一定会记录，这样更可靠。

---

### 3.8 数据字典自检：证明 Oracle 对象真实存在并正在使用

#### 用了什么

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
- `ALL_USERS`
- `USER_USERS`

#### 实现在哪

- `backend/src/main/java/com/campus/trade/config/OracleSchemaValidator.java`
- `backend/src/main/java/com/campus/trade/service/OracleFeatureService.java`

#### 实现了什么功能

- 启动时校验表、字段、约束、索引、序列、触发器、过程、函数、物化视图、调度任务、LOB 表空间是否齐全
- 校验当前 Oracle 连接账号是否符合预期
- 管理后台可以展示 Oracle 对象状态，用于答辩和运维检查

#### 这点为什么很有说服力

> 因为很多项目只是“脚本里写了 Oracle 特性”，但运行时并不校验。我们这里是应用一启动就去查 Oracle 数据字典，确认这些对象真的存在、真的有效、真的放在预期表空间里。

---

## 4. 老师常问的问题与参考回答

### 4.1 你们到底用了 Oracle 11g 的什么，不是换个数据库名字吧？

参考回答：

> 不是简单换数据库。项目里真正用了 Oracle 11g 的表空间拆分、数据库用户和角色授权、序列加触发器主键生成、物化视图、`DBMS_SCHEDULER` 调度任务、LOB 存储与 `DBMS_LOB.SUBSTR`、PL/SQL 过程和函数、数据字典自检，这些都已经落在 SQL 脚本和后端服务里。

### 4.2 为什么说序列加触发器体现了 Oracle 11g 特点？

参考回答：

> 因为 Oracle 11g 没有后来版本更方便的 identity 列。我们采用的是 Oracle 11g 很典型的 `SEQUENCE + BEFORE INSERT TRIGGER` 模式，这是标准 Oracle 思路，不是 MySQL 的 `AUTO_INCREMENT` 思路。

### 4.3 物化视图具体给项目带来了什么？

参考回答：

> 它把用户交易统计预先算好并保存下来，管理后台做排行和统计时就不需要每次都重新聚合订单、商品、用户等多张表，查询更快，也更适合展示型场景。

### 4.4 既然有 Java，为什么还要用 `DBMS_SCHEDULER`？

参考回答：

> 因为这里刷新的是 Oracle 物化视图快照，把调度也放在 Oracle 侧更贴合。这样数据库自己就能按计划刷新分析结果，不必完全依赖应用层定时器。

### 4.5 LOB 在你们项目中只是存图片吗？

参考回答：

> 不是。除了商品图片的 `BLOB`，还有系统公告正文的 `CLOB`，以及业务审计日志里变更前后数据快照的 `CLOB`。所以 LOB 在项目里同时承担了多媒体存储、长文本存储和审计留痕三种角色。

### 4.6 审计日志为什么放数据库，不放 Java 日志？

参考回答：

> Java 日志更偏应用运行日志，而数据库审计日志记录的是业务数据变化本身。我们用 Oracle 触发器保证只要底层表变了，就一定写入 `BUSINESS_AUDIT_LOG`，可靠性更高，也更适合追溯。

### 4.7 你们除了 Oracle 独有特性，还实现了哪些基础数据库对象？

参考回答：

> 基础对象也都完整实现了，包括数据表、数据库用户、表空间、主键、外键、唯一约束、检查约束、索引、视图、序列、触发器、过程、函数、大对象，而且这些对象已经和用户、商品、订单、聊天、客服、公告、审计等业务对应起来了。

### 4.8 怎样证明这些 Oracle 对象在运行，而不是脚本里摆着？

参考回答：

> 后端启动时会跑 `OracleSchemaValidator`，去查 `USER_OBJECTS`、`USER_MVIEWS`、`USER_SCHEDULER_JOBS`、`USER_LOBS`、`ALL_USERS` 等数据字典；管理后台还有 `OracleFeatureService` 可以把这些对象状态查出来展示。所以是运行时真实校验，不是静态写在文档里。

### 4.9 Oracle 11g 中有哪些点是 MySQL 常见做法替代不了的？

参考回答：

> 最明显的是物化视图、`DBMS_SCHEDULER`、更强调的表空间拆分、LOB 体系和 `DBMS_LOB` 工具、以及比较成熟的数据字典体系。主键生成方式上，Oracle 11g 也更典型地使用序列加触发器，而不是自增列。

### 4.10 这个数据库设计对业务有什么帮助，不只是为了炫技吧？

参考回答：

> 不是炫技。表空间拆分提升可维护性，序列加触发器保证 ID 统一生成，物化视图和调度任务支撑后台统计分析，LOB 支撑图片和长文本，触发器和审计日志保证业务追溯，数据字典校验保证部署后的数据库对象完整可用。这些都是直接服务业务和演示稳定性的。

---

## 5. 如果老师问“怎么调用的、怎么实现的”，可以按这个模板回答

通用模板：

> 我们先在 `sql/create_user_and_tablespace.sql` 里完成 Oracle 用户、角色、表空间和权限初始化；再在 `sql/oracle11g_schema.sql` 里创建表、约束、索引、序列、触发器、视图、过程、函数、物化视图、调度任务和 LOB 字段；最后在后端通过 `OracleAnalyticsService`、`OracleFeatureService`、`OracleSchemaValidator` 把这些 Oracle 对象真正接到业务查询、统计分析和启动校验中。

如果老师继续追问，可以分三层说：

1. 存储层：表、索引、LOB、表空间、用户和角色
2. 逻辑层：序列、触发器、过程、函数、物化视图、调度任务
3. 运行层：Java 通过 JDBC 调用 Oracle 对象，并通过数据字典做启动校验和后台展示

### 5.1 可以直接讲的“调用链”

如果老师问“这些 Oracle 对象到底是谁在调、怎么调”，可以直接按下面几条回答。

#### 例 1：管理员查看热销商品排行时怎么调用 Oracle

调用链：

`管理后台页面`
-> `GET /api/admin/stats/hot-products`
-> `AdminController`
-> `StatsService`
-> `OracleAnalyticsService.hotProductsFromView()`
-> 查询 Oracle 视图 `HOT_PRODUCTS`

后端实际调用方式可以概括成：

```java
jdbcTemplate.query("""
    SELECT PRODUCT_ID, PRODUCT_NAME, SALES
    FROM HOT_PRODUCTS
    ORDER BY SALES DESC, PRODUCT_ID DESC
""", ...)
```

答辩时可以这样说：

> 这个功能不是 Java 临时把订单和商品重新聚合一遍，而是管理后台接口最终直接读取 Oracle 里的 `HOT_PRODUCTS` 视图，再把结果返回给前端页面。

#### 例 2：管理员查看用户交易排行时怎么调用 Oracle

调用链：

`管理后台页面`
-> `GET /api/admin/stats/user-trade`
-> `AdminController`
-> `StatsService`
-> `OracleAnalyticsService.userTradeRankingFromSnapshot()`
-> 查询物化视图 `MV_USER_TRADE_SNAPSHOT`

后端调用方式可以概括成：

```java
jdbcTemplate.query("""
    SELECT USER_ID, USERNAME, TOTAL_TRADE_AMOUNT
    FROM MV_USER_TRADE_SNAPSHOT
    ORDER BY TOTAL_TRADE_AMOUNT DESC, USER_ID ASC
""", ...)
```

答辩时可以这样说：

> 这里不是每次临时现算，而是先由 Oracle 物化视图保存统计快照，后台接口只负责读取快照，所以更适合管理端分析页面。

#### 例 3：系统计算商品可售库存时怎么调用 Oracle 函数

调用链：

`商品详情/下单相关业务`
-> `ProductService`
-> `OracleAnalyticsService.productAvailableQuantity(productId)`
-> 调用 Oracle 函数 `FN_PRODUCT_AVAILABLE_QTY`

后端调用方式：

```java
jdbcTemplate.queryForObject(
    "SELECT FN_PRODUCT_AVAILABLE_QTY(?) FROM DUAL",
    Integer.class,
    productId
);
```

答辩时可以这样说：

> 商品可售数量不是只靠某个表字段直接展示，而是由 Oracle 函数统一计算，Java 通过 `SELECT FN_PRODUCT_AVAILABLE_QTY(?) FROM DUAL` 去调用，这样库存规则集中在数据库侧，多个业务接口都能复用。

#### 例 4：管理员手动刷新交易快照时怎么调用 Oracle 过程

调用链：

`管理后台按钮`
-> `POST /api/admin/database/refresh-trade-snapshot`
-> `AdminController`
-> `OracleFeatureService.refreshTradeSnapshotNow()`
-> `OracleAnalyticsService.refreshTradeSnapshot()`
-> 执行 Oracle 过程 `REFRESH_USER_TRADE_SNAPSHOT`

后端调用方式：

```java
jdbcTemplate.execute("BEGIN REFRESH_USER_TRADE_SNAPSHOT; END;");
```

答辩时可以这样说：

> 这里不是只在 SQL 脚本里定义了过程，而是后端真的通过匿名 PL/SQL 块执行它，所以 Oracle 的过程对象已经真实参与到系统运行。

#### 例 5：系统启动时怎么检查 Oracle 特性是否真的存在

调用链：

`Spring Boot 启动`
-> `OracleSchemaValidator.run()`
-> 查询 `USER_OBJECTS`、`USER_MVIEWS`、`USER_SCHEDULER_JOBS`、`USER_LOBS`、`ALL_USERS`
-> 检查对象、权限、表空间和 LOB 布局

答辩时可以这样说：

> 项目启动时会自动查询 Oracle 数据字典，不是只看代码里有没有写，而是检查数据库里这些对象是不是真的存在、状态是不是有效、是不是放在预期表空间里。

### 5.2 Oracle 关键对象本身是怎么实现的

如果老师问“那这些对象自己是怎么做出来的”，可以按下面回答。

#### 1. 主键为什么能自动生成

实现方式：

- 先建序列，比如 `USER_SEQ`
- 再建 `BEFORE INSERT` 触发器，比如 `TRG_USER_INFO_ID`
- 插入时如果主键为空，就自动取 `SEQUENCE.NEXTVAL`

可以口头概括成：

```sql
IF :NEW.USER_ID IS NULL THEN
    SELECT USER_SEQ.NEXTVAL INTO :NEW.USER_ID FROM DUAL;
END IF;
```

答辩说法：

> 这就是 Oracle 11g 里比较经典的序列加触发器方案，主键规则固定在数据库底层，不依赖前端或 Java 手动分配。

#### 2. 审计日志为什么会自动留下来

实现方式：

- 对 `USER_INFO`、`PRODUCT`、`ORDERS`、`SYSTEM_NOTICE` 建审计触发器
- 发生 `INSERT/UPDATE/DELETE` 时
- 触发器统一调用 `WRITE_BUSINESS_AUDIT_LOG`
- 把变更前后快照写入 `BUSINESS_AUDIT_LOG`

可以口头概括成：

```sql
表发生变更
-> 触发器触发
-> 调用 WRITE_BUSINESS_AUDIT_LOG
-> 把 OLD_DATA / NEW_DATA 写入 CLOB 字段
```

答辩说法：

> 这样做的好处是，只要底层表被改动，无论是哪个接口、哪个后台按钮，甚至以后新增脚本，审计日志都会被统一记录下来。

#### 3. 物化视图为什么比普通视图更适合这个项目

实现方式：

- 先定义 `MV_USER_TRADE_SNAPSHOT` 的统计 SQL
- 再定义刷新过程 `REFRESH_USER_TRADE_SNAPSHOT`
- 最后用 `DBMS_SCHEDULER.CREATE_JOB` 定时刷新

答辩说法：

> 普通视图只保存查询逻辑，物化视图会保存已经算好的结果。我们的交易排行、用户统计更偏后台分析，所以物化视图更合适。

### 5.3 可以背下来的“实现步骤”

老师如果问“你从零怎么把 Oracle 这套做出来的”，可以这样分步骤回答：

1. 先建立 Oracle 专用用户、角色和 3 个表空间，完成权限初始化。
2. 再建立业务表，并补上主键、外键、唯一约束、检查约束和索引。
3. 对所有需要自动编号的表建立 `SEQUENCE + TRIGGER`。
4. 对图片、公告、审计快照这类长内容使用 `BLOB/CLOB`，并放到独立 LOB 表空间。
5. 再把统计逻辑下沉为视图、函数、过程和物化视图。
6. 用 `DBMS_SCHEDULER` 做自动刷新。
7. 最后在 Spring Boot 中用 `JdbcTemplate`、`SimpleJdbcCall` 和数据字典查询把这些 Oracle 能力真正接进页面功能和启动校验。

### 5.4 老师问到代码时，最值得点名的几个类

- `backend/src/main/java/com/campus/trade/service/OracleAnalyticsService.java`
说明怎么调用视图、函数、物化视图和过程。
- `backend/src/main/java/com/campus/trade/service/OracleFeatureService.java`
说明怎么把 Oracle 对象状态查出来，展示给管理后台。
- `backend/src/main/java/com/campus/trade/config/OracleSchemaValidator.java`
说明系统启动时如何基于数据字典检查对象是否齐全、是否有效。
- `backend/src/main/java/com/campus/trade/controller/AdminController.java`
说明前端按钮或页面请求最终是怎么落到 Oracle 相关能力上的。

---

## 6. 项目里已经覆盖了哪些数据库要点

| 老师常点名的内容 | 项目中的体现 |
| --- | --- |
| 数据表 | `USER_INFO`、`PRODUCT`、`ORDERS`、`ORDER_ITEM`、`REVIEW`、`REPORT`、`CHAT_*`、`SUPPORT_*`、`SYSTEM_NOTICE`、`BUSINESS_AUDIT_LOG` 等 |
| 用户 | `CAMPUS_TRADE_APP`、`CAMPUS_TRADE_RUNTIME`、`CAMPUS_TRADE_READONLY`、`CAMPUS_TRADE_AUDITOR` |
| 表空间 | `CAMPUS_TRADE_DATA`、`CAMPUS_TRADE_IDX`、`CAMPUS_TRADE_LOB` |
| 主键 | 各业务表 `PK_*` 约束 |
| 外键 | 商品到卖家、订单到买家、聊天到会话、评价到商品等 `FK_*` |
| 索引 | `IDX_PRODUCT_STATUS`、`IDX_ORDER_STATUS_EXPIRE`、`IDX_CHAT_MSG_CONV`、`IDX_BUSINESS_AUDIT_TIME` 等 |
| 视图 | `HOT_PRODUCTS` |
| 序列 | `USER_SEQ`、`PRODUCT_SEQ`、`ORDER_SEQ`、`CHAT_MESSAGE_SEQ` 等 |
| 触发器 | `TRG_*_ID` 主键触发器、`TRG_AUDIT_*` 审计触发器、通知和公告相关触发器 |
| 过程 | `USER_TOTAL_TRADE`、`WRITE_BUSINESS_AUDIT_LOG`、`REFRESH_USER_TRADE_SNAPSHOT` |
| 函数 | `FN_PRODUCT_AVAILABLE_QTY`、`FN_AUDIT_ESCAPE` |
| 大对象 | `BLOB` 商品图片、`CLOB` 公告正文和审计日志快照 |

---

## 7. 最值得展示的关键代码与对象

### 7.1 最能体现 Oracle 11g 存储设计

- `sql/create_user_and_tablespace.sql`
- `sql/oracle11g_storage_layout.sql`

建议讲法：

> 这里可以看出我们不是只建了表，而是先建了数据表空间、索引表空间、LOB 表空间，再给不同数据库用户和角色做权限划分。

### 7.2 最能体现 Oracle 11g 业务逻辑落地

- `sql/oracle11g_schema.sql`

重点看这些对象：

- `CREATE SEQUENCE`
- `CREATE OR REPLACE TRIGGER`
- `CREATE OR REPLACE VIEW HOT_PRODUCTS`
- `CREATE OR REPLACE PROCEDURE USER_TOTAL_TRADE`
- `CREATE OR REPLACE FUNCTION FN_PRODUCT_AVAILABLE_QTY`
- `CREATE MATERIALIZED VIEW MV_USER_TRADE_SNAPSHOT`
- `DBMS_SCHEDULER.CREATE_JOB`

### 7.3 最能体现“不是摆设”的后端接入

- `backend/src/main/java/com/campus/trade/service/OracleAnalyticsService.java`
- `backend/src/main/java/com/campus/trade/config/OracleSchemaValidator.java`
- `backend/src/main/java/com/campus/trade/service/OracleFeatureService.java`

建议讲法：

> 后端不是把 Oracle 当普通 JDBC 数据源，而是真的去调用过程、函数、物化视图、匿名 PL/SQL 块，并查询 Oracle 数据字典做对象完整性检查。

---

## 8. 可以现场展示的 SQL 例子

### 8.1 展示当前连接用户

```sql
SELECT USER FROM DUAL;
```

说明：

> 可以说明当前应用连接的 Oracle 用户是谁，避免被问到是不是直接拿 `SYSTEM` 在跑。

### 8.2 展示物化视图

```sql
SELECT MVIEW_NAME, STALENESS, LAST_REFRESH_DATE
FROM USER_MVIEWS;
```

说明：

> 可以证明物化视图不是概念，而是已经建出来并且可以查看刷新状态。

### 8.3 展示调度任务

```sql
SELECT JOB_NAME, ENABLED, STATE, REPEAT_INTERVAL
FROM USER_SCHEDULER_JOBS;
```

说明：

> 可以证明 `DBMS_SCHEDULER` 的任务已经存在。

### 8.4 展示 LOB 所在表空间

```sql
SELECT TABLE_NAME, COLUMN_NAME, TABLESPACE_NAME
FROM USER_LOBS
ORDER BY TABLE_NAME, COLUMN_NAME;
```

说明：

> 可以证明图片和长文本不是随便存的，而是明确放入 LOB 表空间。

### 8.5 展示 Oracle 函数调用

```sql
SELECT FN_PRODUCT_AVAILABLE_QTY(133) FROM DUAL;
```

说明：

> 可以展示数据库函数直接参与库存可售数量计算。

### 8.6 展示手动刷新快照

```sql
BEGIN
    REFRESH_USER_TRADE_SNAPSHOT;
END;
/
```

说明：

> 可以说明物化视图刷新既支持自动调度，也支持手动触发。

---

## 9. 和 MySQL 的简要对比，答辩时可以这样讲

| 对比点 | 本项目在 Oracle 11g 的体现 | 答辩可说的话 |
| --- | --- | --- |
| 主键生成 | `SEQUENCE + TRIGGER` | 体现 Oracle 11g 的典型实现方式 |
| 统计快照 | 物化视图 `MV_USER_TRADE_SNAPSHOT` | 不只是普通视图，而是把统计结果物化下来 |
| 自动刷新 | `DBMS_SCHEDULER` | 由数据库原生调度任务维护分析对象 |
| 大对象 | `BLOB/CLOB + USER_LOBS + DBMS_LOB.SUBSTR` | Oracle 对 LOB 的支持和管理更完整 |
| 存储管理 | 数据、索引、LOB 表空间拆分 | 更体现 Oracle 的物理存储设计能力 |
| 运行时校验 | 查询 `USER_*`、`ALL_USERS` 数据字典 | 利用 Oracle 数据字典做自检和展示 |

这里最好不要说“Oracle 什么都比 MySQL 强”，而是说：

> 我们这个项目有些地方是数据库通用能力，比如主键、外键、索引、视图；但最能体现 Oracle 11g 特点的，是表空间、序列加触发器、物化视图、调度任务、LOB 管理、PL/SQL 和数据字典自检。这些点在本项目中都已经落地，不是停留在概念层。

---

## 10. 最后 1 分钟总结版

如果老师让你最后总结一次，可以直接说：

> 本项目在 Oracle 11g 上不只是完成了基础建表，而是进一步用了三类能力。第一类是存储与安全能力，包括表空间拆分、独立用户、角色和权限；第二类是数据库逻辑能力，包括序列加触发器、过程、函数、审计触发器、物化视图和调度任务；第三类是运行保障能力，包括通过数据字典对对象、权限、表空间和 LOB 布局做启动校验。对应到业务上，它们分别支撑了商品与订单数据存储、库存与交易统计、后台分析、业务审计和系统演示稳定性。这些都已经在 SQL 脚本和后端服务中实现，不是只停留在文档描述。

---

## 11. 具体是怎么调用的：页面、接口、服务、Oracle 对象一条线讲清

这一节最适合回答老师的两类问题：

- “你说用了 Oracle，那页面上到底是怎么调到它的？”
- “不是只写了 SQL 吧，具体功能怎么展示出来的？”

下面这些调用链，都是项目里已经打通的真实链路。

### 11.1 管理后台数据库页：加载 Oracle 特性状态

#### 调用链

- 前端页面：`frontend/src/pages/AdminPage.jsx`
- 页面动作：管理员进入“管理后台 -> 数据库”页签
- 前端请求：`GET /api/admin/database/oracle-features`
- 后端入口：`AdminController.oracleFeatures()`
- 后端服务：`OracleFeatureService.oracleFeatureStatus()`
- Oracle 查询对象：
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
  - `ALL_USERS`
  - `USER_USERS`

#### 页面上能看到什么

- 当前连接的 Oracle Schema 用户
- 默认表空间、索引表空间、LOB 表空间是否匹配
- 数据表、主键、外键、索引、视图、序列、触发器、过程、函数数量
- 物化视图和调度任务状态
- LOB 列和所在表空间
- Oracle 用户、角色和授权矩阵

#### 答辩时可以这样讲

> 这个页面不是写死的静态说明，而是前端通过 `/api/admin/database/oracle-features` 调后端，后端再去查询 Oracle 数据字典，把当前数据库里的真实对象和状态读出来，所以这里展示的是正在运行的 Oracle 11g 环境，而不是假数据。

---

### 11.2 管理后台数据库页：手动刷新交易快照

#### 调用链

- 前端页面：`frontend/src/pages/AdminPage.jsx`
- 页面动作：点击“刷新交易快照”
- 前端请求：`POST /api/admin/database/refresh-trade-snapshot`
- 后端入口：`AdminController.refreshTradeSnapshot()`
- 后端服务：
  - `OracleFeatureService.refreshTradeSnapshotNow()`
  - `OracleAnalyticsService.refreshTradeSnapshot()`
- Oracle 执行：

```sql
BEGIN
    REFRESH_USER_TRADE_SNAPSHOT;
END;
/
```

- 底层对象：
  - 过程：`REFRESH_USER_TRADE_SNAPSHOT`
  - 物化视图：`MV_USER_TRADE_SNAPSHOT`

#### 页面上能看到什么

- 刷新后数据库页中的“物化视图快照预览”会更新
- 用户交易排行和快照行数会同步变化

#### 答辩时可以这样讲

> 这里不是前端自己重新算统计，而是调用后端接口，让 Oracle 执行 `REFRESH_USER_TRADE_SNAPSHOT` 过程去刷新物化视图。刷新完以后，前端再重新读取快照预览，所以这个按钮体现的是“数据库端维护分析结果”。

---

### 11.3 管理后台统计页：热销商品排行

#### 调用链

- 前端页面：`frontend/src/pages/AdminPage.jsx`
- 页面动作：进入概览页或统计页，加载“热销商品排行”
- 前端请求：`GET /api/admin/stats/hot-products`
- 后端入口：`AdminController.hotProducts()`
- 后端服务：
  - `StatsService.hotProducts()`
  - `OracleAnalyticsService.hotProductsFromView()`
- Oracle 查询：

```sql
SELECT PRODUCT_ID, PRODUCT_NAME, SALES
FROM HOT_PRODUCTS
ORDER BY SALES DESC, PRODUCT_ID DESC
```

- 底层对象：
  - 视图：`HOT_PRODUCTS`

#### 页面上能看到什么

- 管理后台概览区和统计区会显示热销商品排行
- 可以直接看到商品名和销量

#### 答辩时可以这样讲

> 热销排行不是 Java 在内存里临时拼出来的，而是直接查询 Oracle 视图 `HOT_PRODUCTS`。也就是说，后台页面展示的排行结果，本质上就是 Oracle 视图查询结果。

---

### 11.4 管理后台统计页：用户交易排行

#### 调用链

- 前端页面：`frontend/src/pages/AdminPage.jsx`
- 页面动作：进入概览页或统计页，加载“用户交易排行”
- 前端请求：`GET /api/admin/stats/user-trade`
- 后端入口：`AdminController.userTradeRanking()`
- 后端服务：
  - `StatsService.userTradeRanking()`
  - `OracleAnalyticsService.userTradeRankingFromSnapshot()`
- Oracle 查询：

```sql
SELECT USER_ID, USERNAME, TOTAL_TRADE_AMOUNT
FROM MV_USER_TRADE_SNAPSHOT
ORDER BY TOTAL_TRADE_AMOUNT DESC, USER_ID ASC
```

- 底层对象：
  - 物化视图：`MV_USER_TRADE_SNAPSHOT`

#### 页面上能看到什么

- 后台会显示用户交易额排行
- 适合演示“谁是高活跃买家/卖家”

#### 答辩时可以这样讲

> 这里故意没有每次都重新查订单表做聚合，而是直接读 Oracle 物化视图快照。这样既能体现 Oracle 11g 的物化视图，也能说明它确实参与了业务统计页面。

---

### 11.5 用户中心和管理员用户管理：交易摘要

#### 调用链

- 前端页面：
  - `frontend/src/pages/ProfilePage.jsx`
  - `frontend/src/pages/AdminPage.jsx`
- 页面动作：
  - 用户进入个人中心“交易数据”区域
  - 管理员在用户管理区点击某个用户的“交易摘要”
- 前端请求：
  - `GET /api/users/me/trade-summary`
  - `GET /api/admin/users/{userId}/trade-summary`
- 后端入口：
  - `UserController.tradeSummary()`
  - `AdminController.userTradeSummary()`
- 后端服务：
  - `UserService.tradeSummary(userId)`
  - `OracleAnalyticsService.userTotalTradeAmount(userId)`
- Java 调 Oracle 的方式：
  - `SimpleJdbcCall`
  - 调用过程：`USER_TOTAL_TRADE`

#### 页面上能看到什么

- 某个用户的交易总额
- 买家订单数
- 已完成订单数
- 卖家相关订单数
- 发布商品数

#### 答辩时可以这样讲

> 用户摘要里的“总交易额”不是普通 Repository 直接求和，而是后端通过 `SimpleJdbcCall` 调 Oracle 过程 `USER_TOTAL_TRADE` 拿到结果，再组合其他统计项返回给页面。

---

### 11.6 商品详情页：可售库存不是前端自己算，而是调 Oracle 函数

#### 调用链

- 前端页面：`frontend/src/pages/ProductDetailPage.jsx`
- 页面动作：打开某个商品详情页，例如商品 `133`
- 前端请求：`GET /api/products/{productId}`
- 后端入口：`ProductController.getProduct()`
- 后端服务：
  - `ProductService.getProduct()`
  - `ProductService.toDetail()`
  - `OracleAnalyticsService.productAvailableQuantity(productId)`
- Oracle 查询：

```sql
SELECT FN_PRODUCT_AVAILABLE_QTY(?) FROM DUAL
```

- 底层对象：
  - 函数：`FN_PRODUCT_AVAILABLE_QTY`

#### 页面上能看到什么

- 剩余可售数量
- 已售数量
- 锁定库存数量
- 单件/多件商品状态

#### 答辩时可以这样讲

> 商品详情页里展示的可售数量，我没有让前端自己用“总数减已售减锁定”硬算，而是通过后端调用 Oracle 函数 `FN_PRODUCT_AVAILABLE_QTY` 来返回，这样库存规则统一收口在数据库侧。

---

### 11.7 商品图片展示：BLOB 真的被业务页面用了

#### 调用链

- 前端页面：`frontend/src/pages/ProductDetailPage.jsx`
- 页面动作：打开商品详情页，查看商品图片
- 前端请求：`GET /api/products/{productId}/image`
- 后端入口：`ProductController.image()`
- 后端服务：`ProductService.loadImage()`
- Oracle 读取：
  - 表：`PRODUCT`
  - 字段：`PRODUCT_IMAGE BLOB`

#### 页面上能看到什么

- 商品图片预览
- 如果图片不存在，会回退到占位展示

#### 答辩时可以这样讲

> 这里可以证明 BLOB 不是只写在表结构里，而是真的被前端页面读取和展示了。商品图片从 Oracle 的 `PRODUCT.PRODUCT_IMAGE` 字段读出后，再通过图片接口返回给前端。

---

### 11.8 审计日志展示：触发器写入，页面读取 CLOB 预览

#### 调用链

- 触发来源：
  - 管理员审核商品
  - 管理员修改公告
  - 订单状态变化
  - 用户信息变更
- Oracle 自动执行：
  - `TRG_AUDIT_USER_INFO`
  - `TRG_AUDIT_PRODUCT`
  - `TRG_AUDIT_ORDERS`
  - `TRG_AUDIT_SYSTEM_NOTICE`
  - 统一调用过程：`WRITE_BUSINESS_AUDIT_LOG`
- 数据落地：
  - 表：`BUSINESS_AUDIT_LOG`
  - 字段：`OLD_DATA CLOB`
  - 字段：`NEW_DATA CLOB`
- 前端页面：`frontend/src/pages/AdminPage.jsx`
- 页面动作：管理员进入“数据库”页查看“审计日志与 CLOB 留痕”
- 前端请求：`GET /api/admin/database/oracle-features`
- 后端服务：`OracleFeatureService.oracleFeatureStatus()`
- Oracle 查询预览：

```sql
SELECT DBMS_LOB.SUBSTR(OLD_DATA, 260, 1) AS OLD_DATA_PREVIEW,
       DBMS_LOB.SUBSTR(NEW_DATA, 260, 1) AS NEW_DATA_PREVIEW
FROM BUSINESS_AUDIT_LOG
```

#### 页面上能看到什么

- 哪张表被改了
- 改动动作是插入、更新还是删除
- 数据库用户是谁
- 变更前摘要
- 变更后摘要

#### 答辩时可以这样讲

> 这一块最能体现 Oracle 的触发器加 CLOB 方案。业务数据一旦变化，触发器就自动写审计日志；后台数据库页再用 `DBMS_LOB.SUBSTR` 把 CLOB 截成预览文本展示给管理员看。

---

## 12. 现场答辩最推荐的展示顺序

如果你需要边操作边讲，推荐按下面顺序演示。

### 第 1 步：先打开管理后台的“数据库”页

重点讲：

- 当前连接的是哪个 Oracle 用户
- 默认表空间、索引表空间、LOB 表空间
- 系统里真实有哪些表、主键、外键、索引、视图、序列、触发器、过程、函数

这一步最适合回答：

> “你们 Oracle 11g 具体落了哪些对象？”

---

### 第 2 步：点击“刷新交易快照”

重点讲：

- 前端点按钮并不是重新算一遍
- 后端调用 Oracle 过程 `REFRESH_USER_TRADE_SNAPSHOT`
- Oracle 刷新 `MV_USER_TRADE_SNAPSHOT`

这一步最适合回答：

> “物化视图怎么用起来的？”  
> “调度任务和过程具体做了什么？”

---

### 第 3 步：切到统计区，展示热销商品排行和用户交易排行

重点讲：

- 热销排行来自视图 `HOT_PRODUCTS`
- 用户交易排行来自物化视图 `MV_USER_TRADE_SNAPSHOT`
- 不是 Java 临时手算

这一步最适合回答：

> “Oracle 对页面功能的直接支撑体现在哪？”

---

### 第 4 步：打开一个商品详情页

建议就用你现在常演示的商品详情，例如 `/products/133`。

重点讲：

- 商品图片来自 `PRODUCT_IMAGE BLOB`
- 可售库存来自 Oracle 函数 `FN_PRODUCT_AVAILABLE_QTY`
- 审核说明和审核日志能体现后台管理流程

这一步最适合回答：

> “LOB 有什么实际用途？”  
> “函数不是写着玩的吧？”

---

### 第 5 步：现场做一次商品审核或公告修改，再回数据库页看审计日志

重点讲：

- 你先执行一个真实业务动作
- Oracle 触发器自动写入 `BUSINESS_AUDIT_LOG`
- 回到数据库页可以看到新的审计记录和 CLOB 预览

这一步最适合回答：

> “触发器和审计到底怎么体现？”  
> “不是只有应用日志吧？”

---

## 12.1 用 Navicat 做数据库侧展示的答辩版本

这一部分建议作为“网页演示后的数据库侧佐证”。  
也就是说，先在网页里展示功能，再在 Navicat 里证明这些对象真实存在、真实参与了计算和留痕。

### 12.1.1 Navicat 里最值得展示的对象

1. `PRODUCT`
作用：展示商品主表，证明商品名称、价格、库存、状态、审核说明都真实落在数据库里。

2. `HOT_PRODUCTS`
作用：展示热销商品排行视图，证明后台热销排行不是前端写死的。

3. `MV_USER_TRADE_SNAPSHOT`
作用：展示用户交易物化视图，证明交易排行和快照分析真实存在。

4. `FN_PRODUCT_AVAILABLE_QTY`
作用：展示库存函数，证明商品详情页的可售库存来自 Oracle 函数。

5. `USER_TOTAL_TRADE`
作用：展示统计过程，证明用户交易摘要不是临时拼出来的。

6. `BUSINESS_AUDIT_LOG`
作用：展示审计日志表，证明触发器真的把业务改动写入了 Oracle。

### 12.1.2 Navicat 里最推荐执行的 SQL

#### 1. 看当前连接用户

```sql
SELECT USER FROM DUAL;
```

讲法：

> 我现在在 Navicat 里连接的就是项目实际运行时使用的 Oracle 用户，不是另外建的演示库。

#### 2. 看热销商品视图

```sql
SELECT *
FROM HOT_PRODUCTS
ORDER BY SALES DESC, PRODUCT_ID DESC;
```

讲法：

> 管理后台里的热销商品排行，本质上就是查这张 Oracle 视图的结果。

#### 3. 看用户交易物化视图

```sql
SELECT USER_ID, USERNAME, TOTAL_TRADE_AMOUNT
FROM MV_USER_TRADE_SNAPSHOT
ORDER BY TOTAL_TRADE_AMOUNT DESC, USER_ID ASC;
```

讲法：

> 后台用户交易排行并不是每次重算订单表，而是直接读取 Oracle 物化视图快照。

#### 4. 看库存函数

```sql
SELECT FN_PRODUCT_AVAILABLE_QTY(133) AS AVAILABLE_QTY
FROM DUAL;
```

讲法：

> 商品详情页显示的可售库存，后端调的就是这个 Oracle 函数，所以库存规则是收口在数据库层的。

#### 5. 看调度任务

```sql
SELECT JOB_NAME, ENABLED, STATE, REPEAT_INTERVAL
FROM USER_SCHEDULER_JOBS;
```

讲法：

> 这能证明 `DBMS_SCHEDULER` 对应的任务已经真实建出来了，并且不是只停留在脚本里。

#### 6. 看物化视图状态

```sql
SELECT MVIEW_NAME, STALENESS, LAST_REFRESH_DATE
FROM USER_MVIEWS;
```

讲法：

> 这里可以直接看到物化视图对象和最近刷新时间，说明交易快照确实是被维护的。

#### 7. 看 LOB 存储布局

```sql
SELECT TABLE_NAME, COLUMN_NAME, TABLESPACE_NAME
FROM USER_LOBS
ORDER BY TABLE_NAME, COLUMN_NAME;
```

讲法：

> 商品图片、公告正文、审计前后数据快照这些字段，都是 Oracle 的 LOB 对象，而且单独放在 LOB 表空间中。

#### 8. 看审计日志

```sql
SELECT AUDIT_ID,
       ENTITY_TYPE,
       ENTITY_KEY,
       ACTION_TYPE,
       CHANGED_AT,
       DBMS_LOB.SUBSTR(OLD_DATA, 120, 1) AS OLD_PREVIEW,
       DBMS_LOB.SUBSTR(NEW_DATA, 120, 1) AS NEW_PREVIEW
FROM BUSINESS_AUDIT_LOG
ORDER BY AUDIT_ID DESC;
```

讲法：

> 这里可以看到 Oracle 触发器自动写入的审计日志，前后变化摘要也可以直接在 Navicat 里读出来。

---

## 12.2 网页和 Navicat 配合展示的最佳顺序

建议始终遵循一个原则：

> 先网页展示功能，再用 Navicat 展示数据库证据。

这样老师会更容易理解“数据库对象是如何支撑页面功能的”，而不是只看到一堆数据库对象名。

### 12.2.1 推荐组合一：数据库页 + Navicat 元数据

1. 先打开管理员“数据库”页  
讲当前 Schema 用户、表空间、对象数量。

2. 再切 Navicat 执行：

```sql
SELECT USER FROM DUAL;
SELECT MVIEW_NAME, STALENESS, LAST_REFRESH_DATE FROM USER_MVIEWS;
SELECT JOB_NAME, ENABLED, STATE FROM USER_SCHEDULER_JOBS;
```

作用：

- 证明数据库页不是写死的
- 证明物化视图和调度任务真实存在

### 12.2.2 推荐组合二：统计页 + Navicat 视图/物化视图

1. 先在网页里展示“热销商品排行”和“用户交易排行”
2. 再切 Navicat 执行：

```sql
SELECT * FROM HOT_PRODUCTS ORDER BY SALES DESC, PRODUCT_ID DESC;
SELECT USER_ID, USERNAME, TOTAL_TRADE_AMOUNT
FROM MV_USER_TRADE_SNAPSHOT
ORDER BY TOTAL_TRADE_AMOUNT DESC, USER_ID ASC;
```

作用：

- 证明后台排行直接来自 Oracle 对象
- 说明 Oracle 不只是存储层，还承担统计层角色

### 12.2.3 推荐组合三：商品详情页 + Navicat 库存函数

1. 先打开商品详情页，例如 `/products/133`
2. 记住页面上的可售库存数字
3. 再切 Navicat 执行：

```sql
SELECT FN_PRODUCT_AVAILABLE_QTY(133) FROM DUAL;
```

作用：

- 证明商品详情页库存来自 Oracle 函数
- 回答“库存是不是前端自己减出来的”这类问题

### 12.2.4 推荐组合四：审核动作 + Navicat 审计日志

1. 先在网页里做一次真实动作
例如：审核商品、修改公告、调整商品状态。

2. 再切 Navicat 执行：

```sql
SELECT AUDIT_ID,
       ENTITY_TYPE,
       ENTITY_KEY,
       ACTION_TYPE,
       CHANGED_AT
FROM BUSINESS_AUDIT_LOG
ORDER BY AUDIT_ID DESC;
```

作用：

- 证明 Oracle 触发器已经自动留痕
- 回答“你怎么证明触发器真的生效了”

---

## 12.3 如果老师说“直接用 Navicat 给我看”，就这样操作

如果老师不想先看网页，而是直接要求用 Navicat 证明数据库实现，可以按下面顺序演示。

1. 先执行 `SELECT USER FROM DUAL;`
作用：证明当前连接的是项目实际 Oracle 用户。

2. 打开 `PRODUCT` 表结构
作用：证明商品名称、价格、库存、状态、审核说明等字段都真实存在。

3. 打开 `HOT_PRODUCTS`
作用：证明热销排行来自视图。

4. 打开 `MV_USER_TRADE_SNAPSHOT`
作用：证明交易排行来自物化视图快照。

5. 执行 `SELECT FN_PRODUCT_AVAILABLE_QTY(133) FROM DUAL;`
作用：证明库存计算来自 Oracle 函数。

6. 查看 `USER_TOTAL_TRADE`、`REFRESH_USER_TRADE_SNAPSHOT`
作用：证明过程对象真实存在并参与统计与刷新。

7. 查看 `TRG_AUDIT_PRODUCT`、`TRG_AUDIT_ORDERS`
作用：证明自动审计不是应用层日志模拟出来的。

8. 最后查 `BUSINESS_AUDIT_LOG`
作用：把“对象存在”落实到“业务动作已产生真实记录”。

这套顺序的优点是：

- 先证明连接环境
- 再证明核心业务表
- 再证明统计对象
- 再证明函数和过程
- 最后用审计日志收尾，最有说服力

---

## 12.4 Navicat 展示时最常见的老师追问

### 12.4.1 你怎么证明网页上的排行真的是数据库算出来的？

参考回答：

> 我可以在 Navicat 直接查询 `HOT_PRODUCTS` 和 `MV_USER_TRADE_SNAPSHOT`，然后和网页里的热销排行、用户交易排行逐项对照。如果结果一致，就说明页面数据直接来自 Oracle 视图和物化视图。

### 12.4.2 你怎么证明库存不是前端自己算的？

参考回答：

> 我可以在 Navicat 执行 `SELECT FN_PRODUCT_AVAILABLE_QTY(133) FROM DUAL;`，再对照商品详情页显示的库存数字。两边一致，就能证明库存规则统一放在 Oracle 函数里。

### 12.4.3 你怎么证明触发器真的生效了？

参考回答：

> 我先在网页里做一个真实业务动作，比如审核商品；然后再回 Navicat 查 `BUSINESS_AUDIT_LOG`。如果能看到一条新的审计记录，就说明 Oracle 触发器已经自动执行。

### 12.4.4 你怎么证明用了物化视图和调度任务？

参考回答：

> 我可以在 Navicat 直接查 `USER_MVIEWS` 和 `USER_SCHEDULER_JOBS`。这样老师能直接看到 Oracle 中真实存在的物化视图对象和调度任务对象。

### 12.4.5 你怎么证明 LOB 不是只写在表结构里？

参考回答：

> 一方面我可以在网页里展示商品图片、公告正文和审计日志摘要，另一方面我可以在 Navicat 里查 `USER_LOBS`。这样就能证明这些大对象字段既存在于 Oracle 中，也已经被系统功能真正使用。

---

## 13. 老师追问“具体是怎么实现的”时，推荐用这套句式

### 13.1 讲调用链的标准句式

你可以直接按这个模板说：

> 这个功能在前端是某个页面按钮或某个区域触发的，前端通过对应的 REST 接口访问 Spring Boot 后端；后端 Controller 进入 Service 层后，不是只查普通表，而是会继续调用 Oracle 的视图、函数、过程、物化视图或数据字典对象；最终把结果封装成页面需要的数据结构返回，所以页面上看到的内容，本质上是 Oracle 11g 对象参与计算后的结果。

### 13.2 讲“不是摆设”的标准句式

> 我们不是只在 SQL 脚本里声明了这些 Oracle 对象，而是让它们真的参与了页面功能。比如热销排行直接查 `HOT_PRODUCTS`，用户交易排行直接查 `MV_USER_TRADE_SNAPSHOT`，库存直接调用 `FN_PRODUCT_AVAILABLE_QTY`，交易总额直接调用 `USER_TOTAL_TRADE`，审计日志则由触发器自动写入 `BUSINESS_AUDIT_LOG`。

### 13.3 讲“为什么这样设计”的标准句式

> 这样设计的目的，是把适合数据库层统一处理的规则放回 Oracle 11g。这样做有三个好处：第一，规则更集中，不会散落在多个接口里；第二，统计和审计更稳定，不容易漏；第三，更能体现 Oracle 11g 本身的特性，而不是只把它当成普通存储容器。

---

## 14. 一句话版的“功能对应 Oracle 特性”总结

如果老师最后问一句“那这些特性分别支撑了什么功能”，可以直接这样收尾：

> 表空间和用户角色支撑了数据库部署与权限隔离；序列加触发器支撑了主键自动生成；视图和物化视图支撑了后台排行和交易分析；过程和函数支撑了交易额统计与库存计算；`DBMS_SCHEDULER` 支撑了快照定时刷新；BLOB/CLOB 支撑了商品图片、公告正文和审计留痕；数据字典查询支撑了系统启动校验和后台数据库工作台展示。

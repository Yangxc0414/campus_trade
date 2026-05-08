# CCF-A风格图表AI绘图提示词

> 本文档包含校园二手交易平台报告中所有图表的优化版AI绘图提示词，符合CCF-A论文标准的科研风格。

---

## CCF-A论文图表通用规范

| 规范项 | 要求 |
|--------|------|
| **配色方案** | 以黑白灰为主色调，辅以少量高对比度强调色（深蓝#003366、深红#8B0000、深绿#006400） |
| **字体规范** | 无衬线字体（Arial/Helvetica），字号统一，标题加粗 |
| **线条规范** | 实线=主要关系，虚线=辅助/可选关系，线宽1-2pt |
| **标注规范** | 图注位于图表正下方，格式"图X-X 图表名称" |
| **布局规范** | 元素对齐工整，间距均匀，留白适当 |
| **无装饰** | 避免阴影、渐变、3D效果、过度圆角 |
| **高对比度** | 确保黑白打印时清晰可辨 |
| **学术严谨** | 使用标准UML、ER、架构图符号 |

---

## 图3-1 系统整体架构图

**章节**：第三章 系统设计  
**类型**：三层架构图  
**建议工具**：draw.io / Visio / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的三层系统架构图，采用黑白灰为主色调，辅以深蓝(#003366)强调色。

整体布局为自上而下的三层结构，每层用浅灰色矩形背景框包裹，层间用深灰色1pt实线箭头连接，标注通信协议。

【顶层 - 浏览器层】
- 背景色：浅灰(#F5F5F5)
- 标题："浏览器层（React 19）"，Arial 14pt加粗，居中
- 内含5个白色矩形组件框，水平均匀排列，边框1pt深灰实线：
  - HomePage（首页）
  - PublishPage（发布页）
  - OrdersPage（订单页）
  - SupportPage（客服页）
  - AdminPage（管理页）
- 每个框内文字：Arial 10pt，居中

【中间层 - 后端服务层】
- 背景色：浅蓝灰(#E8EDF2)
- 标题："后端服务层（Spring Boot 3.3.4）"，Arial 14pt加粗，居中
- 分为上下两行：
  - 上行：Controller层、Service层、Repository层，三个白色矩形水平排列
  - 下行：Security(JWT)、AI Agent层(DeepSeek API)，两个白色矩形水平排列
- 每个框边框1pt深灰实线，内部文字Arial 10pt

【底层 - 数据库层】
- 背景色：浅灰(#F0F0F0)
- 标题："数据库层（Oracle 11g）"，Arial 14pt加粗，居中
- 内含多个白色小矩形，网格排列（4列×4行）：
  - 表空间、用户、角色、表
  - 序列、触发器、索引、视图
  - 物化视图、存储过程、函数、调度任务
  - 审计日志、LOB
- 每个框边框1pt深灰实线，内部文字Arial 9pt

【连接线标注】
- 顶层→中间层：深蓝色实线箭头，标注"HTTP/SSE"，Arial 9pt
- 中间层→底层：深蓝色实线箭头，标注"JDBC HikariCP + ojdbc8"，Arial 9pt

图注位于图正下方："图3-1 系统整体架构图"，Arial 11pt加粗，居中。
```

---

## 图3-2 前端组件架构图

**章节**：第三章 系统设计  
**类型**：树形结构图  
**建议工具**：draw.io / Mermaid / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的前端组件树形架构图，采用黑白灰为主色调，辅以深蓝(#003366)和深绿(#006400)强调色。

整体布局为自上而下的树形结构，节点间用1pt深灰实线连接。

【根节点】
- 白色圆角矩形（2pt圆角），边框1.5pt深灰实线
- 内容："App"，Arial 12pt加粗，居中

【第二层】
- 白色圆角矩形："Router（React Router v6）"
- 从App到Router用1pt深灰实线箭头连接

【第三层 - 三类路由】
从Router分出三条分支，用不同颜色区分：
1. 深蓝色矩形："PublicRoute（未登录）"
2. 深绿色矩形："ProtectedRoute（需登录）"
3. 深红色矩形："AdminRoute（需管理员）"

【第四层 - 页面组件】
每个路由下方悬挂其子页面，白色小矩形，1pt灰边框：

PublicRoute下：
- AuthPage（登录页）
- HomePage（首页）

ProtectedRoute下（6个，两行排列）：
- PublishPage、ProductDetailPage、OrdersPage
- MessagesPage、ProfilePage、SupportPage

AdminRoute下：
- AdminPage（管理页）
- AgentDeskPage（AI坐席页）
- OpsWorkbenchPage（运维台）

【右侧 - 全局布局】
用虚线矩形框标注"全局布局"，内含：
- AppLayout → Header、Sidebar、NotificationBadge
- 用1pt灰色虚线连接

图注位于图正下方："图3-2 前端组件架构图"，Arial 11pt加粗，居中。
```

---

## 图3-3 后端分层架构图

**章节**：第三章 系统设计  
**类型**：包结构图  
**建议工具**：draw.io / Visio / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的后端包结构图，采用黑白灰为主色调，辅以深蓝(#003366)强调色。

整体布局为自上而下的分层结构，顶层为根包，下方为9个子包。

【根包】
- 浅灰色大矩形，边框1.5pt深灰实线
- 内容："com.campus.trade"，Arial 14pt加粗，居中

【子包层 - 3×3网格排列】
每个子包用白色矩形表示，边框1pt深灰实线，内部列出关键类名（Arial 9pt）：

第一行：
1. config（配置类）- 深蓝边框
   - SecurityConfig, JwtConfig, AiConfig, DatabaseConfig
2. controller（控制器层）- 深蓝边框
   - 14个Controller（列出主要的4-5个，其余用"..."表示）
3. service（服务层）- 深蓝边框
   - 30+个Service（列出主要的4-5个，其余用"..."表示）

第二行：
4. repository（数据访问层）- 深绿边框
   - 18个Repository（列出主要的4-5个）
5. model（实体层）- 深绿边框
   - 17个Entity（列出主要的4-5个）
6. dto（数据传输对象）- 深绿边框
   - 14个DTO（列出主要的4-5个）

第三行：
7. security（安全组件）- 深红边框
   - JWT Filter, Token Provider
8. exception（异常处理）- 深红边框
   - ApiException, GlobalExceptionHandler
9. scheduler（定时任务）- 深红边框
   - OrderExpirationScheduler

【层间关系】
- controller → service：1pt深灰实线箭头，标注"调用"
- service → repository：1pt深灰实线箭头，标注"调用"
- repository → model：1pt深灰实线箭头，标注"映射"

图注位于图正下方："图3-3 后端分层架构图"，Arial 11pt加粗，居中。
```

---

## 图3-4 系统功能模块结构图

**章节**：第三章 系统设计  
**类型**：功能分解图  
**建议工具**：draw.io / Visio / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的系统功能模块结构图，采用黑白灰为主色调，辅以深蓝、深绿、深橙三种强调色区分三大子系统。

整体布局为自上而下的树形分解结构。

【顶层】
- 白色大矩形，边框2pt深灰实线
- 内容："Campus Trade 校园二手交易平台"，Arial 14pt加粗，居中

【第二层 - 三大子系统】
从顶层分出三个分支，用不同颜色边框区分：

1. 深蓝色边框矩形："前端（React 19 + Vite）"
2. 深绿色边框矩形："后端（Spring Boot 3.3.4）"
3. 深橙色边框矩形："数据库（Oracle 11g）"

【第三层 - 子模块】

前端子系统下（9个模块，3×3网格）：
- 首页模块、发布模块、订单模块、消息模块、个人中心
- 客服模块、管理模块、AI坐席模块、运维台模块
- 每个模块：白色小矩形，1pt灰边框，Arial 9pt

后端子系统下（7层，水平排列）：
- Controller层、Service层、Repository层
- Model层、DTO层、Security层、Scheduler层
- 每个层：白色小矩形，1pt灰边框，Arial 9pt

数据库子系统下（10种对象，2×5网格）：
- 表空间、用户、角色、表、序列
- 触发器、索引、视图、存储过程、审计日志
- 每个对象：白色小矩形，1pt灰边框，Arial 9pt

【连接线】
- 同色实线连接各层级，线宽1pt

图注位于图正下方："图3-4 系统功能模块结构图"，Arial 11pt加粗，居中。
```

---

## 图3-5 数据库ER图

**章节**：第三章 系统设计  
**类型**：ER关系图（Crow's Foot表示法）  
**建议工具**：draw.io / Visio / TikZ / dbdiagram.io

### 提示词

```
请绘制一个符合CCF-A论文标准的数据库ER图，使用Crow's Foot表示法，采用黑白灰为主色调。

整体布局为核心实体居中、辅助实体环绕的放射状结构。

【核心实体（7个）- 居中区域，深蓝边框】
每个实体用白色矩形表示，上半部分为实体名（Arial 11pt加粗），下半部分为关键属性列表（Arial 9pt），属性后标注PK/FK约束：

1. USER_INFO（用户表）
   - user_id(PK), username, password_hash, nickname, phone, email, avatar_url, role, status, created_at

2. PRODUCT（商品表）
   - product_id(PK), seller_id(FK→USER_INFO), category_id(FK→CATEGORY), title, description, price, original_price, status, created_at

3. ORDERS（订单表）
   - order_id(PK), buyer_id(FK→USER_INFO), seller_id(FK→USER_INFO), total_amount, status, created_at, paid_at, completed_at

4. ORDER_ITEM（订单明细）
   - item_id(PK), order_id(FK→ORDERS), product_id(FK→PRODUCT), quantity, unit_price

5. CATEGORY（分类表）
   - category_id(PK), name, parent_id(FK→self), sort_order

6. REVIEW（评价表）
   - review_id(PK), order_id(FK→ORDERS), reviewer_id(FK→USER_INFO), rating, content, created_at

7. REPORT（举报表）
   - report_id(PK), reporter_id(FK→USER_INFO), target_type, target_id, reason, status

【辅助实体（10个）- 环绕区域，深灰边框】
- CHAT_CONVERSATION, CHAT_MESSAGE（聊天相关）
- SUPPORT_CONVERSATION, SUPPORT_MESSAGE（客服相关）
- USER_SESSION, USER_NOTIFICATION, SYSTEM_NOTICE（用户相关）
- PRODUCT_AUDIT_LOG, ORDER_STATUS_LOG, BUSINESS_AUDIT_LOG（审计相关）

【关系线】
- 一对多：1端实心圆，多端三叉（Crow's Foot），1pt深灰实线
- 自引用关系：CATEGORY.parent_id，用1pt灰色虚线弧线
- 核心实体间关系线用深蓝色，辅助实体关系线用深灰色

【图例】
右下角放置图例框：
- PK = 主键
- FK = 外键
- 实线 = 必须关系
- 虚线 = 可选关系

图注位于图正下方："图3-5 数据库ER图"，Arial 11pt加粗，居中。
```

---

## 图4-1 订单状态流转图

**章节**：第四章 系统实现  
**类型**：有限状态机图  
**建议工具**：draw.io / Mermaid / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的订单状态流转图（有限状态机），采用黑白灰为主色调，辅以深蓝(#003366)和深红(#8B0000)强调色。

整体布局为水平流程，状态节点从左到右排列。

【状态节点】
用圆角矩形（2pt圆角）表示，边框1.5pt，内部文字Arial 11pt加粗居中：

1. PENDING（待支付）- 白色填充，深灰边框
2. PAID（已支付）- 浅蓝填充(#E8EDF2)，深蓝边框
3. COMPLETED（已完成）- 浅绿填充(#E8F5E9)，深绿边框
4. CANCELLED（已取消）- 浅红填充(#FFEBEE)，深红边框

【状态转换箭头】
- PENDING → PAID：深蓝色实线箭头，标注"买家支付"，Arial 9pt
- PAID → COMPLETED：深绿色实线箭头，标注"确认收货"，Arial 9pt
- PENDING → CANCELLED：深红色实线箭头，标注"买家取消"，Arial 9pt
- PAID → CANCELLED：深红色虚线箭头，标注"申请退款"，Arial 9pt

【超时自动取消机制】
- 从PENDING出发，用深红色虚线弧线箭头回到CANCELLED
- 箭头上方标注："超时30分钟自动取消"
- 箭头旁用灰色小矩形注释框说明："OrderExpirationScheduler定时检测"

【初始/终止状态】
- 初始状态：实心小圆点，用1pt深灰实线箭头指向PENDING
- 终止状态：双层同心圆（内实心），从COMPLETED和CANCELLED指向

图注位于图正下方："图4-1 订单状态流转图"，Arial 11pt加粗，居中。
```

---

## 图4-2 AI Agent架构图

**章节**：第四章 系统实现  
**类型**：受控Agent架构图  
**建议工具**：draw.io / Visio / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的AI Agent架构图，采用黑白灰为主色调，辅以深蓝(#003366)强调色。

整体布局为自上而下的分层流程结构。

【顶层 - 用户请求入口】
- 白色矩形，边框1.5pt深灰实线
- 内容："用户请求"，Arial 12pt加粗
- 下方标注输入类型："自然语言文本 / 结构化参数"

【第二层 - AgentOrchestrator（编排器）】
- 浅蓝色矩形(#E8EDF2)，边框2pt深蓝实线
- 内容："AgentOrchestrator"，Arial 13pt加粗
- 下方小字："意图识别 → 路由分发 → 结果聚合"，Arial 9pt

【第三层 - 5个专业助手】
水平排列5个白色矩形，边框1pt深灰实线，每个矩形上方用深蓝色小标签标注编号：

1. 发布助手（PublishAgent）
   - 功能："商品标题/描述/定价建议"
2. 客服助手（SupportAgent）
   - 功能："智能问答/问题分类"
3. 审核助手（AuditAgent）
   - 功能："内容合规检测"
4. 商品分析助手（ProductInsightAgent）
   - 功能："商品竞争力分析"
5. 卖家洞察助手（SellerInsightAgent）
   - 功能："销售数据洞察"

每个助手与Orchestrator之间用1pt深灰实线双向箭头连接。

【第四层 - DeepSeek API】
- 白色矩形，边框1.5pt深灰实线
- 内容："DeepSeek API"，Arial 12pt加粗
- 下方标注："大语言模型推理服务"

【底层 - 受控上下文管理】
- 浅灰色矩形(#F5F5F5)，边框1pt深灰虚线
- 内容分三栏：
  - "系统提示词模板"
  - "上下文窗口控制"
  - "响应格式约束"

【连接线标注】
- AgentOrchestrator → DeepSeek API：深蓝色实线箭头，标注"受控调用"
- DeepSeek API → 受控上下文：深灰色实线箭头，标注"上下文注入"

图注位于图正下方："图4-2 AI Agent架构图"，Arial 11pt加粗，居中。
```

---

## 图4-3 交易链路流程图

**章节**：第四章 系统实现  
**类型**：业务流程图  
**建议工具**：draw.io / Mermaid / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的交易链路流程图，采用黑白灰为主色调，辅以深蓝(#003366)强调色。

整体布局为自左到右的水平流程图，包含7个主要步骤。

【流程节点】
用白色圆角矩形（2pt圆角）表示，边框1pt深灰实线，内部文字Arial 10pt居中：

1. 发布商品
2. 浏览搜索
3. 聊天议价
4. 创建订单
5. 支付
6. 确认收货
7. 评价

【连接箭头】
- 步骤间用1pt深灰实线箭头连接，箭头从左指向右
- 每个箭头上方标注触发条件（Arial 8pt深灰色）：
  - 发布→浏览："卖家上架"
  - 浏览→聊天："买家咨询"
  - 聊天→订单："达成意向"
  - 订单→支付："生成订单"
  - 支付→收货："支付成功"
  - 收货→评价："确认收货"

【分支流程】
在"聊天议价"节点下方，用深红色虚线箭头引出分支：
- "放弃购买"（终止）

在"支付"节点下方，用深红色虚线箭头引出分支：
- "超时取消"（回到发布商品，用灰色虚线弧线）

【参与者标注】
在流程图上方，用灰色虚线框标注三个参与者区域：
- 卖家区域：覆盖"发布商品"
- 买家区域：覆盖"浏览搜索"、"聊天议价"、"创建订单"、"支付"、"确认收货"、"评价"
- 系统区域：覆盖"支付"（系统处理支付逻辑）

图注位于图正下方："图4-3 交易链路流程图"，Arial 11pt加粗，居中。
```

---

## 图4-4 SSE实时推送架构图

**章节**：第四章 系统实现  
**类型**：实时通信架构图  
**建议工具**：draw.io / Visio / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的SSE实时推送架构图，采用黑白灰为主色调，辅以深蓝(#003366)和深绿(#006400)强调色。

整体布局为左右对称的双边结构，左侧为用户端，右侧为管理员端，中间为服务端。

【左侧 - 用户端】
- 白色矩形，边框1pt深灰实线
- 内容："用户浏览器"，Arial 11pt加粗
- 下方小字："SSE连接（EventSource）"，Arial 9pt

【右侧 - 管理员端】
- 白色矩形，边框1pt深灰实线
- 内容："管理员浏览器"，Arial 11pt加粗
- 下方小字："SSE连接（EventSource）"，Arial 9pt

【中间 - 服务端（三层结构）】

第一层：SupportService（客服服务）
- 浅蓝色矩形(#E8EDF2)，边框1.5pt深蓝实线
- 内容："SupportService"，Arial 12pt加粗
- 功能标注："消息持久化 / 会话管理"

第二层：SupportRealtimeService（实时推送服务）
- 浅绿色矩形(#E8F5E9)，边框1.5pt深绿实线
- 内容："SupportRealtimeService"，Arial 12pt加粗
- 功能标注："SSE连接管理 / 事件分发"

第三层：SSE连接池
- 白色矩形，边框1pt深灰实线
- 内容："SSE连接池"，Arial 11pt
- 内部用小圆点表示多个连接实例

【数据流箭头】
- 用户→SupportService：深蓝色实线箭头，标注"发送消息（HTTP POST）"
- SupportService→SupportRealtimeService：深灰色实线箭头，标注"消息事件"
- SupportRealtimeService→用户：深绿色实线箭头，标注"实时推送（SSE）"
- SupportRealtimeService→管理员：深绿色实线箭头，标注"实时推送（SSE）"
- 管理员→SupportService：深蓝色实线箭头，标注"回复消息（HTTP POST）"

【事件类型标注】
在SSE箭头旁用灰色小标签框列出事件类型：
- NEW_MESSAGE（新消息）
- CONVERSATION_UPDATE（会话更新）
- TYPING_INDICATOR（输入指示）

图注位于图正下方："图4-4 SSE实时推送架构图"，Arial 11pt加粗，居中。
```

---

## 附录D 项目文件结构图

**章节**：附录D  
**类型**：目录树结构图  
**建议工具**：draw.io / Mermaid / Treeviz / TikZ

### 提示词

```
请绘制一个符合CCF-A论文标准的项目文件结构图（目录树），采用黑白灰为主色调，辅以蓝色(frontend)、绿色(backend)、橙色(sql)三种强调色区分三大模块。

整体布局为自上而下的树形展开结构，左侧对齐。

【根目录】
- 白色矩形，边框2pt深灰实线
- 内容："campus-trade/"，Arial 13pt加粗
- 图标：文件夹符号

【一级子目录 - 三个模块】
从根目录分出三个分支，用不同颜色边框区分：

1. frontend/ - 深蓝色边框(#003366)
   - 标签："前端模块（React 19 + Vite）"
   
2. backend/ - 深绿色边框(#006400)
   - 标签："后端模块（Spring Boot 3.3.4）"
   
3. sql/ - 深橙色边框(#CC6600)
   - 标签："数据库脚本（Oracle 11g）"

【frontend/ 子目录展开】
用蓝色系浅色背景框包裹，内部列出关键文件/目录：
- src/
  - components/（组件目录）
  - pages/（页面目录）
  - services/（服务目录）
  - utils/（工具目录）
  - App.jsx
  - main.jsx
- public/
- package.json
- vite.config.js

【backend/ 子目录展开】
用绿色系浅色背景框包裹，内部列出关键文件/目录：
- src/main/java/com/campus/trade/
  - controller/
  - service/
  - repository/
  - model/
  - dto/
  - config/
  - security/
  - exception/
  - scheduler/
- src/main/resources/
  - application.yml
- pom.xml

【sql/ 子目录展开】
用橙色系浅色背景框包裹，内部列出关键文件：
- schema.sql（表结构）
- seed.sql（初始数据）
- procedures/（存储过程）
- triggers/（触发器）
- views/（视图）

【样式规范】
- 文件夹节点：白色矩形，1pt深灰实线边框，左侧带小三角展开符号
- 文件节点：白色矩形，1pt灰色虚线边框
- 层级缩进：每级缩进20px
- 连接线：1pt灰色实线，垂直+水平折线

图注位于图正下方："附录D 项目文件结构图"，Arial 11pt加粗，居中。
```

---

## 绘图工具推荐

| 图表类型 | 推荐工具 | 备选工具 |
|----------|----------|----------|
| 架构图 | draw.io | Visio, TikZ |
| 组件图 | draw.io | Mermaid, PlantUML |
| ER图 | draw.io | dbdiagram.io, Visio |
| 流程图 | draw.io | Mermaid, TikZ |
| 状态机图 | draw.io | Mermaid, PlantUML |
| 目录树 | draw.io | Treeviz, TikZ |

### draw.io导出设置
- 格式：SVG（矢量）或 PNG（300dpi）
- 背景：透明或白色
- 字体：嵌入Arial字体
- 尺寸：宽度不超过16cm（A4页面宽度）

### TikZ模板参考
```latex
\usepackage{tikz}
\usetikzlibrary{shapes.geometric, arrows.meta, positioning}
\definecolor{deepblue}{RGB}{0, 51, 102}
\definecolor{deepred}{RGB}{139, 0, 0}
\definecolor{deepgreen}{RGB}{0, 100, 0}
```

# 校园二手交易平台系统

基于 `React + Vite` 前端、`Spring Boot + JPA + JWT` 后端、`Oracle 11g` 数据库实现的前后端分离项目，已按 `doc.md` 的核心要求完成用户、商品、订单、评价、举报、统计分析和系统维护功能。

## 项目结构

```text
.
├─ backend   Spring Boot 后端
├─ frontend  React 单页应用
├─ sql       Oracle 11g 建库脚本
└─ doc.md    原始需求文档
```

## 当前实现

- 用户注册、登录、JWT 鉴权
- 用户资料修改、密码修改
- 商品发布、编辑、下架、搜索、分类筛选、图片上传
- 支持发布单件商品或多件同款商品，按锁定库存和已成交数量自动判断是否售罄
- 管理员商品审核、商品状态调整
- 订单创建、支付、取消、完成
- 商品评价、卖家评分
- 商品举报、管理员处理
- 数据统计：热门商品、用户交易排行、分类销售统计
- 系统维护：分类管理、公告发布
- Oracle 11g 会话表、商品审核日志、订单状态日志、系统公告表
- 启动时自动校验 Oracle 表、列、索引、序列、触发器、视图、存储过程

## Oracle 11g 持久化说明

业务相关存储已统一落库，当前不再只有“结果状态”，还会保存关键过程数据：

- `PRODUCT.PRODUCT_IMAGE`：商品图片，`BLOB`
- `PRODUCT.TOTAL_QUANTITY / SOLD_QUANTITY / RESERVED_QUANTITY`：商品总库存、已成交数量、已锁定数量
- `USER_SESSION`：登录会话、失效原因、设备信息、IP
- `PRODUCT_AUDIT_LOG`：商品审核和状态流转历史
- `ORDER_STATUS_LOG`：订单创建、支付、取消、完成历史
- `SYSTEM_NOTICE`：系统公告和维护通知

## Oracle 11g 初始化

默认数据库连接配置：

- 地址：`jdbc:oracle:thin:@localhost:1521:ORCL`
- 用户：`system`
- 密码：`123456`

先在 Oracle 11g 中执行：

```sql
@D:\Users\20691\Desktop\新建文件夹 (4)\sql\oracle11g_schema.sql
```

脚本会创建：

- 业务表：`USER_INFO`、`CATEGORY`、`PRODUCT`、`ORDERS`、`ORDER_ITEM`、`REVIEW`、`REPORT`
- 新增表：`USER_SESSION`、`PRODUCT_AUDIT_LOG`、`ORDER_STATUS_LOG`、`SYSTEM_NOTICE`
- 序列：主业务表和新增日志/公告/会话表全部使用 Oracle 序列
- 触发器：主键自动赋值
- 视图：`HOT_PRODUCTS`
- 存储过程：`USER_TOTAL_TRADE`
- 索引：商品、订单、举报、会话、审核日志、订单日志、公告状态等索引

## 启动方式

### 1. 启动后端

```powershell
cd D:\Users\20691\Desktop\新建文件夹 (4)\backend
mvn spring-boot:run
```

后端地址：

- `http://localhost:8080`

首次启动会自动补充默认用户、示例商品和一条系统公告：

- 管理员：`admin / 123456`
- 普通用户：`student / 123456`

### 2. 启动前端

```powershell
cd D:\Users\20691\Desktop\新建文件夹 (4)\frontend
npm install
npm run dev
```

前端地址：

- `http://localhost:5173`

如需修改接口地址，可创建 `frontend/.env`：

```env
VITE_API_BASE_URL=http://localhost:8080/api
```

## 关键页面

- 登录 / 注册页
- 商品首页
- 商品详情页
- 发布商品页
- 订单管理页
- 个人中心页
- 管理后台页

## Oracle 11g 对齐点

- 状态值与 Oracle 脚本约束完全一致：待审核 / 在售 / 已售 / 下架 / 已驳回
- 举报状态与 Oracle 脚本约束完全一致：待处理 / 已处理 / 已驳回
- 订单状态与 Oracle 脚本约束完全一致：待支付 / 已支付 / 已完成 / 已取消
- 商品图片使用 Oracle `BLOB`
- 商品库存按 Oracle 字段 `TOTAL_QUANTITY / SOLD_QUANTITY / RESERVED_QUANTITY` 管理，单件商品完成交易后变为已售，多件商品按累计成交量售罄
- 公告内容使用 Oracle `CLOB`
- 会话、审核历史、订单历史均以数据库为准

## 构建验证

已完成本地验证：

- `backend`：`mvn -q -DskipTests package`
- `frontend`：`npm run lint`
- `frontend`：`npm run build`

## 注意

- 本次只完成了代码层和脚本层校验，当前会话中没有连接真实 Oracle 11g 实例做端到端联调。
- 实际部署前，请先执行 `sql/oracle11g_schema.sql`，再启动后端，让启动校验器检查数据库对象是否齐全。

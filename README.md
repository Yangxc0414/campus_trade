# 校园二手交易平台

> 基于 React + Spring Boot + Oracle 11g 的前后端分离校园二手物品交易平台

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | React 18 + Vite + Ant Design |
| 后端 | Spring Boot 3 + JPA + JWT + Oracle 11g |
| 桌面端 | Electron (可选) |

## 功能概览

### 买家功能
- **商品浏览**：首页推荐、分类筛选、关键词搜索
- **商品详情**：多图展示、卖家信息、实时聊天
- **下单购买**：支持单件和多件商品，自动库存管理
- **订单管理**：待支付、已支付、已完成、已取消
- **评价系统**：交易完成后对商品和卖家评分

### 卖家功能
- **发布商品**：图文详情、价格设定、库存管理
- **商品管理**：编辑、下架、查看销售数据
- **消息中心**：与买家实时沟通

### 管理员功能
- **商品审核**：上架前审核商品信息
- **举报处理**：处理用户举报的违规商品
- **数据统计**：热门商品、交易排行、分类销售分析
- **系统维护**：分类管理、公告发布

## 快速开始

### 环境要求

- Node.js >= 16
- JDK 17+
- Maven 3.8+
- Oracle 11g Express Edition

### 数据库初始化

```sql
-- 执行建库脚本
@sql/oracle11g_schema.sql
-- 执行示例数据填充
@sql/oracle11g_demo_seed.sql
```

### 启动后端

```bash
cd backend
mvn spring-boot:run
```

后端默认运行在 `http://localhost:8080`

### 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端默认运行在 `http://localhost:5173`

## 默认账号

| 角色 | 用户名 | 密码 |
|------|--------|------|
| 管理员 | admin | 123456 |
| 普通用户 | student | 123456 |

## 项目结构

```
├── backend/          # Spring Boot 后端
│   ├── src/main/java/# 业务代码
│   ├── src/main/resources/# 配置文件
│   └── pom.xml
├── frontend/         # React 前端
│   ├── src/
│   │   ├── components/  # 通用组件
│   │   ├── pages/       # 页面组件
│   │   ├── api/         # API 请求封装
│   │   └── context/     # 全局状态
│   └── package.json
├── sql/              # Oracle 数据库脚本
│   ├── oracle11g_schema.sql      # 建表脚本
│   └── oracle11g_demo_seed.sql   # 示例数据
└── desktop-workbench/  # Electron 桌面端（可选）
```

## 核心设计

### 数据库
- 所有业务表使用 Oracle 序列自增主键
- 商品图片存储为 BLOB，公告内容存储为 CLOB
- 完整审计日志：商品审核、订单状态变更、用户会话

### API 设计
- RESTful 风格，统一 `/api` 前缀
- JWT Token 认证，支持刷新机制
- 前后端分离，CORS 跨域配置

## License

MIT

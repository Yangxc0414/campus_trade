一、项目名称

校园二手交易平台系统

系统目标：

为校园学生提供一个安全、便捷的二手商品交易平台，实现商品发布、浏览、交易、评价等功能，同时管理员能够对系统进行管理和维护。

二、需求分析
2.1 系统背景

随着高校学生消费需求的增加，大量闲置物品（教材、电子设备、生活用品等）被低效处理。建立一个校园二手交易平台可以：

提高资源利用率

降低学生消费成本

促进校园环保循环经济

因此开发一个基于 Java + Oracle 11g 的校园二手交易管理系统。

2.2 系统角色

系统至少包含两个角色：

1 普通用户（学生）

功能：

用户注册登录

浏览商品

发布商品

修改商品信息

搜索商品

购买商品

查看订单

评价商品

2 管理员

功能：

用户管理

商品审核

订单管理

举报处理

数据统计

系统维护

三、系统功能模块设计

系统功能模块如下：

校园二手交易平台
│
├── 用户管理模块
│   ├── 用户注册
│   ├── 用户登录
│   ├── 用户信息修改
│   └── 用户权限管理
│
├── 商品管理模块
│   ├── 发布商品
│   ├── 修改商品
│   ├── 删除商品
│   ├── 商品审核
│   └── 商品分类
│
├── 商品浏览模块
│   ├── 商品列表
│   ├── 商品详情
│   ├── 商品搜索
│   └── 模糊查询
│
├── 交易订单模块
│   ├── 创建订单
│   ├── 查看订单
│   ├── 订单支付
│   └── 订单取消
│
├── 评价系统模块
│   ├── 商品评价
│   └── 用户评分
│
├── 举报管理模块
│   ├── 举报商品
│   └── 举报处理
│
└── 统计分析模块
    ├── 热门商品统计
    ├── 用户交易统计
    └── 分类销售统计
四、系统总体设计

系统采用 B/S 架构：

用户浏览器
     │
     │HTTP
     ▼
Web服务器(Java)
     │
     │JDBC
     ▼
Oracle 11g 数据库
五、ER 图设计（核心实体）

系统主要实体：

用户(User)
商品(Product)
商品分类(Category)
订单(Order)
订单详情(OrderItem)
评价(Review)
举报(Report)
管理员(Admin)

ER关系：

用户 —— 发布 —— 商品
用户 —— 购买 —— 订单
订单 —— 包含 —— 商品
用户 —— 评价 —— 商品
用户 —— 举报 —— 商品
商品 —— 属于 —— 商品分类

ER结构：

User (1) ------ (N) Product

User (1) ------ (N) Order

Order (1) ------ (N) OrderItem

Product (1) ------ (N) Review

User (1) ------ (N) Review

Product (N) ------ (1) Category

User (1) ------ (N) Report
六、Oracle 数据库关系表设计
1 用户表
USER_INFO

字段：

字段	类型	说明
user_id	NUMBER	用户ID
username	VARCHAR2(50)	用户名
password	VARCHAR2(100)	密码
email	VARCHAR2(100)	邮箱
phone	VARCHAR2(20)	电话
register_time	DATE	注册时间
role	VARCHAR2(10)	用户角色

SQL：

CREATE TABLE USER_INFO (
    user_id NUMBER PRIMARY KEY,
    username VARCHAR2(50) UNIQUE,
    password VARCHAR2(100),
    email VARCHAR2(100),
    phone VARCHAR2(20),
    register_time DATE,
    role VARCHAR2(10)
);
七、商品分类表
CATEGORY
CREATE TABLE CATEGORY (
    category_id NUMBER PRIMARY KEY,
    category_name VARCHAR2(50)
);

示例：

书籍

电子产品

生活用品

服装

八、商品表
PRODUCT
CREATE TABLE PRODUCT (
    product_id NUMBER PRIMARY KEY,
    product_name VARCHAR2(100),
    description VARCHAR2(500),
    price NUMBER(10,2),
    seller_id NUMBER,
    category_id NUMBER,
    status VARCHAR2(20),
    create_time DATE,
    product_image BLOB,
    CONSTRAINT fk_seller
        FOREIGN KEY (seller_id) REFERENCES USER_INFO(user_id),
    CONSTRAINT fk_category
        FOREIGN KEY (category_id) REFERENCES CATEGORY(category_id)
);

status：

在售

已售

下架

九、订单表
ORDERS
CREATE TABLE ORDERS (
    order_id NUMBER PRIMARY KEY,
    buyer_id NUMBER,
    order_time DATE,
    total_price NUMBER(10,2),
    order_status VARCHAR2(20),
    CONSTRAINT fk_buyer
        FOREIGN KEY (buyer_id) REFERENCES USER_INFO(user_id)
);

订单状态：

待支付

已支付

已完成

已取消

十、订单详情表
ORDER_ITEM
CREATE TABLE ORDER_ITEM (
    item_id NUMBER PRIMARY KEY,
    order_id NUMBER,
    product_id NUMBER,
    quantity NUMBER,
    price NUMBER(10,2),
    CONSTRAINT fk_order
        FOREIGN KEY (order_id) REFERENCES ORDERS(order_id),
    CONSTRAINT fk_product
        FOREIGN KEY (product_id) REFERENCES PRODUCT(product_id)
);
十一、评价表
REVIEW
CREATE TABLE REVIEW (
    review_id NUMBER PRIMARY KEY,
    user_id NUMBER,
    product_id NUMBER,
    rating NUMBER,
    comment VARCHAR2(500),
    review_time DATE,
    CONSTRAINT fk_review_user
        FOREIGN KEY (user_id) REFERENCES USER_INFO(user_id),
    CONSTRAINT fk_review_product
        FOREIGN KEY (product_id) REFERENCES PRODUCT(product_id)
);

评分：

1~5 星

十二、举报表
REPORT
CREATE TABLE REPORT (
    report_id NUMBER PRIMARY KEY,
    reporter_id NUMBER,
    product_id NUMBER,
    reason VARCHAR2(500),
    report_time DATE,
    status VARCHAR2(20),
    CONSTRAINT fk_report_user
        FOREIGN KEY (reporter_id) REFERENCES USER_INFO(user_id),
    CONSTRAINT fk_report_product
        FOREIGN KEY (product_id) REFERENCES PRODUCT(product_id)
);
十三、Oracle 必须使用的对象设计

老师要求的对象：

对象	用途
表	存储数据
索引	提高查询效率
视图	简化查询
序列	自动生成ID
触发器	自动更新状态
存储过程	统计分析
1 序列
CREATE SEQUENCE user_seq START WITH 1;
CREATE SEQUENCE product_seq START WITH 1;
CREATE SEQUENCE order_seq START WITH 1;
2 索引
CREATE INDEX idx_product_name
ON PRODUCT(product_name);
3 视图

热门商品视图：

CREATE VIEW HOT_PRODUCTS AS
SELECT p.product_id,
       p.product_name,
       COUNT(o.item_id) sales
FROM PRODUCT p
LEFT JOIN ORDER_ITEM o
ON p.product_id = o.product_id
GROUP BY p.product_id, p.product_name;
4 触发器

订单完成后商品自动变为 已售

CREATE OR REPLACE TRIGGER trg_product_sold
AFTER INSERT ON ORDER_ITEM
FOR EACH ROW
BEGIN
UPDATE PRODUCT
SET status='已售'
WHERE product_id = :NEW.product_id;
END;
5 存储过程

统计用户交易金额：

CREATE OR REPLACE PROCEDURE user_total_trade(
    uid IN NUMBER
)
IS
total NUMBER;
BEGIN
SELECT SUM(total_price)
INTO total
FROM ORDERS
WHERE buyer_id = uid;

DBMS_OUTPUT.PUT_LINE('交易总额:' || total);
END;
十四、统计分析功能

系统提供以下统计：

1 热门商品排行

SELECT product_name, COUNT(*) sales
FROM ORDER_ITEM
GROUP BY product_name
ORDER BY sales DESC;

2 用户交易排行

SELECT buyer_id, SUM(total_price)
FROM ORDERS
GROUP BY buyer_id;

3 分类销售统计

SELECT category_id, COUNT(*)
FROM PRODUCT
GROUP BY category_id;
十五、系统界面设计

主要界面：

1 登录界面
2 商品首页
3 商品详情页
4 发布商品页
5 订单管理页
6 管理员后台

- 数据库 : Oracle 11g

- 连接地址 : jdbc:oracle:thin:@localhost:1521:ORCL

- 用户名 : system

- 密码 : 123456
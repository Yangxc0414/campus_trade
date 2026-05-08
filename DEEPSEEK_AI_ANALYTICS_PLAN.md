# 基于 DeepSeek 的 AI 经营分析方案

## 1. 文档目标

本文档用于规划当前校园二手交易平台仓库的 AI 经营分析能力，目标是基于现有 `Oracle 11g + Spring Boot + React` 架构，接入 DeepSeek API，实现以下 5 类能力：

1. AI 经营周报
2. 自然语言问数
3. 商品诊断卡
4. 卖家画像
5. 异常发现

本文档只给方案建议，不涉及直接修改现有代码。

## 2. 总体原则

### 2.1 角色分工

- Oracle / 后端统计接口负责提供真实、可审计、可重复计算的指标。
- DeepSeek 负责解释、归因、归类、建议，不负责直接充当数据库或统计引擎。
- 前端负责展示 AI 结论、证据指标、风险提示和下一步建议。

### 2.2 明确边界

- AI 不直接连接数据库。
- AI 不直接生成并执行自由 SQL。
- AI 不直接修改业务数据。
- AI 不自动进行审核、封禁、下架、公告发布等高风险动作。
- AI 输出必须绑定证据指标和置信度。

### 2.3 设计原则

- 先做“解释层”，后做“预测层”。
- 先做“白名单工具调用”，不做“自由问库”。
- 先做“结构化 JSON 输出”，不做自由文本直出。
- 先做“管理后台内部使用”，再考虑用户侧能力。

## 3. 当前仓库可直接利用的数据基础

### 3.1 已有统计能力

现有仓库已经具备一批可直接复用的统计结果和数据源：

- Dashboard 概览
  - 注册用户数
  - 商品总数
  - 待审核商品数
  - 订单总数
  - 待处理举报数
  - 平台总交易额
- 热门商品排行
- 用户交易排行
- 分类销量统计

对应代码位置：

- `backend/src/main/java/com/campus/trade/service/StatsService.java`
- `backend/src/main/java/com/campus/trade/service/OracleAnalyticsService.java`
- `backend/src/main/java/com/campus/trade/repository/TradeOrderRepository.java`
- `backend/src/main/java/com/campus/trade/repository/OrderItemRepository.java`

### 3.2 比普通统计更有价值的行为与过程数据

除了聚合统计，当前仓库还有一批很适合 AI 分析的数据：

- 商品审核日志
  - `PRODUCT_AUDIT_LOG`
  - 可用于审核效率、审核异常、驳回原因模式分析
- 订单状态日志
  - `ORDER_STATUS_LOG`
  - 可用于订单流转、取消率、状态卡点分析
- 聊天会话与消息
  - `CHAT_CONVERSATION`
  - `CHAT_MESSAGE`
  - 可用于聊天活跃度、互动转化、低转化商品识别
- 用户会话
  - `USER_SESSION`
  - 可用于活跃度、登录风险、设备/IP 异常分析
- 举报与评价
  - 可用于风险评分、商品质量判断、卖家画像

对应代码位置：

- `backend/src/main/java/com/campus/trade/model/ProductAuditLog.java`
- `backend/src/main/java/com/campus/trade/model/OrderStatusLog.java`
- `backend/src/main/java/com/campus/trade/model/ChatConversation.java`
- `backend/src/main/java/com/campus/trade/model/ChatMessage.java`
- `backend/src/main/java/com/campus/trade/model/UserSession.java`

### 3.3 当前数据能力的上限

当前仓库更接近“交易结果库 + 过程日志库”，还不是完整的“行为分析平台”。

暂时缺少的数据包括：

- 商品曝光量
- 商品点击量
- 搜索词日志
- 页面停留时长
- 推荐位来源
- 首页入口来源
- 每日指标快照表

这意味着：

- 可以较好地做经营复盘、风险分析、诊断建议。
- 不能一开始就做特别可信的“真实转化率预测”或“推荐优化归因”。

## 4. 总体架构建议

建议把 AI 能力分成四层：

### 4.1 指标层

由 Oracle 视图、SQL 聚合、后端 service 提供稳定指标，作为 AI 的唯一事实来源。

### 4.2 工具层

后端暴露一组内部统计工具接口，模型只能调用这些工具。

示例工具：

- `get_dashboard(period)`
- `get_hot_products(period, limit)`
- `get_category_sales(period, limit)`
- `get_user_trade_ranking(period, limit)`
- `get_pending_products(limit)`
- `get_pending_reports(limit)`
- `get_product_diagnosis_metrics(productId, period)`
- `get_seller_profile_metrics(userId, period)`
- `get_anomaly_candidates(period)`
- `search_metric_catalog(question)`

### 4.3 AI 编排层

后端新增一层 AI 编排服务：

- 拼装 prompt
- 控制工具调用
- 兜底重试
- 校验 JSON 输出
- 记录审计日志
- 缓存结果

### 4.4 展示层

前端管理后台新增 AI 区块，展示：

- AI 结论
- 证据指标
- 风险标签
- 建议动作
- 置信度
- 生成时间

## 5. DeepSeek 接入建议

### 5.1 模型选择

建议分工如下：

- `deepseek-chat`
  - 作为默认主模型
  - 用于周报生成
  - 用于自然语言问数
  - 用于商品诊断和卖家画像
  - 用于工具调用
- `deepseek-reasoner`
  - 用于离线深度复盘
  - 用于复杂根因分析
  - 不建议作为第一阶段在线主模型

### 5.2 选择原因

- `deepseek-chat` 更适合日常低延迟、结构化输出、工具调用类任务。
- `deepseek-reasoner` 更适合复杂推理，但时延和输出长度都更大，更适合离线分析。
- 官方文档当前对 `deepseek-reasoner` 的 Tool Calls 能力有信息不一致的情况。
  - 价格页显示支持 Tool Calls。
  - reasoning guide 仍写着不支持 Function Calling。
- 因此第一阶段应按保守策略处理：
  - 在线问数和工具调用统一使用 `deepseek-chat`
  - `deepseek-reasoner` 只用于离线深度分析或后续验证后再放开

### 5.3 输出方式

所有 AI 输出都建议使用 JSON Output，返回结构化结果，而不是自由文本。

原因：

- 方便前端渲染
- 方便后端校验
- 方便记录审计日志
- 便于后续做评估

### 5.4 DeepSeek 使用注意事项

- 使用 `base_url=https://api.deepseek.com`
- API Key 只放后端，不放前端
- JSON Output 时 prompt 中必须显式出现 `json`
- 需要给出目标输出 JSON 样例
- 需要合理设置 `max_tokens`
- 需要对“空 content”做重试和降级

## 6. 功能一：AI 经营周报

### 6.1 目标

把现有经营统计变成管理者可读的周报，输出：

- 本周变化
- 重点异常
- 原因猜测
- 经营建议
- 需要管理员跟进的事项

### 6.2 推荐输入

周报不建议直接传原始表，而是传后端聚合后的摘要对象。

推荐输入字段：

- 本周 dashboard
- 上周 dashboard
- 本周热销商品 Top N
- 上周热销商品 Top N
- 本周分类销量 Top N
- 上周分类销量 Top N
- 本周用户交易排行 Top N
- 本周待审核商品摘要
- 本周待处理举报摘要
- 本周商品审核耗时摘要
- 本周订单状态流转摘要
- 本周聊天转化摘要

### 6.3 推荐输出结构

```json
{
  "period": "2026-W12",
  "summary": "本周平台交易额上升，但电子产品类举报率明显提升。",
  "top_changes": [
    {
      "metric": "total_trade_amount",
      "direction": "up",
      "change_rate": 0.18,
      "evidence": "较上周增长18%"
    }
  ],
  "anomalies": [
    {
      "title": "电子产品举报率异常上升",
      "severity": "high",
      "evidence": "举报数从4升至11"
    }
  ],
  "possible_causes": [
    "部分电子产品描述不完整，买卖双方预期不一致",
    "近期上架集中，审核压力增大"
  ],
  "recommended_actions": [
    "提高电子产品上架信息完整性要求",
    "优先审核电子产品待审队列",
    "抽查高举报商品的聊天记录和历史审核记录"
  ],
  "confidence": "medium"
}
```

### 6.4 适合落地的页面形态

- 后台首页右侧增加“AI 周报卡片”
- 后台新增“AI 周报详情页”
- 支持按周、按月切换
- 支持导出 Markdown / PDF

### 6.5 建议的触发方式

- 每周一凌晨自动生成上周周报
- 管理员可手动点击“重新生成”
- 如果数据量较小，也可加每日简报

## 7. 功能二：自然语言问数

### 7.1 目标

让管理员输入自然语言问题，AI 返回：

- 结论
- 使用了哪些指标
- 对应证据
- 风险说明
- 建议后续追问

### 7.2 典型问题

- 最近 7 天哪类商品成交效率最高
- 哪些商品聊天很多但没成交
- 哪些卖家通过审核快但成交差
- 哪些类目本周取消率最高
- 待审核商品里哪些优先处理价值最高

### 7.3 核心约束

- 模型不能直连数据库
- 模型不能生成自由 SQL
- 模型只能调用定义好的统计工具
- 问题如果超出工具覆盖范围，需要明确回答“当前没有足够数据”

### 7.4 回答结构建议

```json
{
  "answer": "最近7天成交效率最高的是书籍类。",
  "evidence": [
    {
      "metric": "category_conversion_proxy",
      "value": "书籍类 0.37"
    }
  ],
  "limitations": [
    "当前没有曝光和点击数据，成交效率基于上架到成交与聊天转化代理指标计算"
  ],
  "follow_ups": [
    "查看书籍类高成交商品清单",
    "查看书籍类卖家画像"
  ]
}
```

### 7.5 落地重点

- 建一个“指标目录”
- 每个指标说明定义、统计口径、支持时间范围
- 模型先匹配指标目录，再调用工具，不要盲目自由发挥

## 8. 功能三：商品诊断卡

### 8.1 目标

针对单个商品，给管理员一张 AI 诊断卡，输出：

- 成交潜力
- 风险信号
- 描述质量
- 互动情况
- 建议动作

### 8.2 为什么建议叫“成交潜力”而不是“成交概率”

当前仓库缺少曝光和点击数据，无法构建真正可信的转化漏斗。

因此更建议输出：

- 高 / 中 / 低成交潜力
- 或 0 到 100 的潜力评分

而不是直接输出“87% 成交概率”这种看似精确、实际不可校准的数字。

### 8.3 推荐输入

- 商品基本信息
  - 类目
  - 价格
  - 发布时间
  - 当前状态
  - 描述长度
  - 是否有图片
- 商品互动信息
  - 会话数
  - 消息数
  - 买家数
  - 最近互动时间
- 商品交易信息
  - 是否成交
  - 下单数
  - 取消数
- 商品风险信息
  - 举报数
  - 举报状态
  - 审核日志
- 卖家背景信息
  - 卖家历史成交
  - 卖家评分
  - 卖家历史举报率

### 8.4 推荐输出

- `potential_score`
- `risk_level`
- `description_quality`
- `interaction_status`
- `key_signals`
- `recommended_actions`

### 8.5 典型建议

- 建议补充图片
- 建议优化标题
- 建议下调价格区间
- 建议优先审核
- 建议重点巡检
- 建议查看聊天记录

## 9. 功能四：卖家画像

### 9.1 目标

帮助管理员识别不同类型卖家：

- 高转化卖家
- 高风险卖家
- 高互动低成交卖家
- 高上架低通过卖家
- 新活跃卖家

### 9.2 推荐画像维度

- 上架商品数
- 审核通过率
- 成交订单数
- 取消率
- 被举报率
- 平均评分
- 平均成交速度
- 会话活跃度
- 聊天转化代理指标

### 9.3 推荐输出标签

- `high_conversion`
- `high_risk`
- `high_interaction_low_conversion`
- `new_active_seller`
- `review_sensitive`

### 9.4 典型应用

- 后台用户列表增加“AI 标签”
- 用户详情页增加“卖家画像卡”
- 对高风险卖家做人工巡检排序

## 10. 功能五：异常发现

### 10.1 目标

自动发现经营异常，而不是只展示静态榜单。

### 10.2 推荐做法

先用统计规则找候选异常，再让 AI 做解释，不要让 AI 直接从原始明细里“猜异常”。

推荐流程：

1. 后端规则或 SQL 找异常候选
2. 组装异常上下文
3. DeepSeek 解释异常、给出可能原因和处理建议

### 10.3 第一批可做的异常

- 某类商品举报率本周显著上升
- 某卖家短期大量上架但审核通过率很低
- 某些商品聊天量高但下单很少
- 某类商品取消率异常升高
- 某类商品审核平均耗时突然拉长
- 某些卖家会话活跃但评分持续下降

### 10.4 推荐输出结构

```json
{
  "anomaly_type": "category_report_rate_spike",
  "severity": "high",
  "subject": "电子产品",
  "evidence": [
    "本周举报数 11",
    "上周举报数 4",
    "增幅 175%"
  ],
  "possible_causes": [
    "商品成色描述不一致",
    "近期审核门槛偏松"
  ],
  "suggested_actions": [
    "抽查电子产品近期上架商品",
    "收紧电子产品字段完整性规则"
  ]
}
```

## 11. 建议新增的内部工具接口

下面这些不是对模型公开的 HTTP 接口，而是后端提供给 AI 编排层调用的工具集合。

### 11.1 周报类工具

- `get_weekly_dashboard(period, compare_period)`
- `get_weekly_hot_products(period, limit)`
- `get_weekly_category_sales(period, limit)`
- `get_weekly_user_trade(period, limit)`
- `get_weekly_pending_summary(period)`
- `get_weekly_audit_efficiency(period)`
- `get_weekly_order_flow(period)`
- `get_weekly_chat_conversion(period)`

### 11.2 问数类工具

- `query_metric(metric_name, period, filters)`
- `get_metric_definition(metric_name)`
- `list_available_metrics()`
- `run_predefined_analysis(analysis_name, params)`

### 11.3 商品类工具

- `get_product_diagnosis_metrics(product_id, period)`
- `get_product_chat_summary(product_id, period)`
- `get_product_risk_summary(product_id, period)`
- `get_product_audit_summary(product_id)`

### 11.4 卖家类工具

- `get_seller_profile_metrics(user_id, period)`
- `get_seller_risk_summary(user_id, period)`
- `get_seller_conversion_summary(user_id, period)`

### 11.5 异常类工具

- `get_anomaly_candidates(period)`
- `get_category_risk_changes(period, compare_period)`
- `get_seller_behavior_changes(period, compare_period)`
- `get_product_interaction_conversion_gap(period)`

## 12. Prompt 设计建议

### 12.1 系统提示词原则

系统提示词必须明确：

- 你不是数据库
- 所有数字必须来自工具返回值
- 不允许捏造缺失指标
- 缺少数据时必须明确说明限制
- 输出必须是 JSON
- 每条结论都要附证据

### 12.2 周报 Prompt 重点

- 让模型优先写“变化”和“异常”
- 不要写空泛运营套话
- 不要堆概念
- 每条建议必须可以执行

### 12.3 问数 Prompt 重点

- 先识别问题属于哪个分析主题
- 只调用必要工具
- 若工具不覆盖，直接回答“不支持”
- 输出中必须包含口径限制

## 13. 数据与安全建议

### 13.1 数据最小化

发给 DeepSeek 的数据应尽量是脱敏后的汇总，不传全量明细。

优先传：

- 聚合指标
- Top N 样本
- 匿名用户标识
- 摘要文本

避免传：

- token
- IP 原文
- 联系方式
- 原始敏感聊天文本

### 13.2 聊天数据处理建议

如果要分析聊天内容：

- 先做脱敏
- 优先传摘要而不是全文
- 高风险场景只传会话统计，不传具体内容

### 13.3 审计建议

建议记录：

- 触发人
- 提问内容
- 调用的工具
- 工具返回摘要
- 模型返回 JSON
- 最终展示内容

## 14. 分期落地建议

### 14.1 一期

优先做：

- AI 经营周报
- 自然语言问数

原因：

- 投入最小
- 不需要新增太多业务数据
- 能最快证明 AI 价值

### 14.2 二期

再做：

- 商品诊断卡
- 卖家画像

原因：

- 需要补更多中间聚合指标
- 需要定义统一的评分口径

### 14.3 三期

最后做：

- 异常发现中心
- 自动推送
- 更复杂的根因分析

原因：

- 需要历史快照和基线比较
- 需要更完善的评估体系

## 15. 当前最建议补的数据

如果要让后续 AI 分析更强，建议优先补这些数据：

- 商品每日快照
  - 状态
  - 价格
  - 会话数
  - 订单数
  - 举报数
- 搜索词日志
- 商品曝光与点击
- 首页推荐位曝光
- 商品编辑历史
- 卖家响应时长指标

这会显著提升：

- 成交潜力判断
- 问数准确度
- 异常分析可信度
- 周报解释质量

## 16. 评估与验收建议

### 16.1 周报评估

- 是否引用了真实指标
- 是否抓住真正异常
- 建议是否可执行
- 是否存在明显幻觉

### 16.2 问数评估

- 工具调用是否正确
- 口径是否一致
- 对“不支持问题”是否能诚实拒答
- 结果是否可追溯

### 16.3 诊断卡评估

- 风险标签是否与人工判断一致
- 建议是否具体
- 是否避免伪精确数字

## 17. 一句话结论

对当前仓库，最正确的接入姿势不是“让 DeepSeek 替代统计系统”，而是：

以 Oracle 和后端聚合作为真值层，以 DeepSeek 作为解释层、问数层和诊断层，先落地 AI 周报与自然语言问数，再逐步扩展到商品诊断、卖家画像和异常发现。

## 18. DeepSeek 官方资料

- DeepSeek API 文档首页  
  https://api-docs.deepseek.com/zh-cn/

- DeepSeek 模型与价格  
  https://api-docs.deepseek.com/zh-cn/quick_start/pricing

- DeepSeek JSON Output  
  https://api-docs.deepseek.com/zh-cn/guides/json_mode

- DeepSeek 推理模型  
  https://api-docs.deepseek.com/zh-cn/guides/reasoning_model

## 19. 备注

本方案默认：

- 当前平台以管理后台内部使用为主
- 现阶段优先做“可解释经营分析”
- 不将 AI 用于自动执法、自动处罚、自动审核


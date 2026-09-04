# STORY.md · TDS 景区门票分销系统 毕业答辩演示文稿

## ① 用户意图对齐
- **目标受众**：本科毕业设计答辩评委（高校教师），场合=毕业答辩现场。
- **核心目标**：让评委相信系统需求清晰、架构合理、AI 智能模块有技术深度、测试充分、可部署运行；记住"景区门票分销 + RAG/NL2SQL 智能模块"这一差异化亮点。
- **PPT 长度**：15 页（封面 + 目录 + 5 章节扉页 + 7 内容页 + 致谢），Hero 占比 3/15≈20%。
- **视觉调性**：学术严谨 / 蓝白克制 / 证据驱动 / 撑满优先。
- **内容边界**：必讲=背景意义、需求(7实体)、架构、业务闭环、AI 模块、测试通过率、部署；不讲=逐行代码、学校行政流程；禁碰=虚构数据（所有数字取自仓库真实评测）。

## ② 页面布局骨架
- 目录声明 5 章，全篇严格 5 个 `type: section` 扉页（03/05/07/11/13），编号 01–05 连续，与目录逐字一致。
- Hero 页：封面(1)、AI 模块(10)、致谢(15)；占比 20%，互不相邻，间隔 ≥1 个 supporting。
- rhythm：封面 peak → 目录 transition → 各 section transition → 内容 valley → AI 页 peak → 致谢 peak。无连续 ≥3 valley。
- 非对称版式 ≥40%：内容页多采用左大图+右侧文字 / 非对称双栏 / 流程时间轴 / 上大图+下方卡片；仅 section 与 cover/ending 用全屏视觉类。
- 对称版式预算：全篇 0 页使用 N 卡片横排（学术风禁用营销式等宽卡）。

## ③ 页面大纲（15 页）

### 01 · 封面 (cover / hero / peak)
- layout: 全屏视觉+大标题（深蓝顶条 + 中央论文式标题）
- visual: L1 封面主视觉（TDS 系统标识/景区意象），visual_role anchor
- density: 字数约 40 / 留白约 25%
- anti_pattern: 禁党政红金、印章、烟花、人物大头照、金装饰
- description: 《TDS 景区门票分销系统》毕业设计答辩；副标：基于 Spring Boot 与 RAG 的智能分销平台；汇报人 黄欣（学号 2340709101）；指导教师 ___；2026 年。

### 02 · 目录 (catalog / supporting / transition)
- layout: 左深蓝栏编号目录
- visual: L3 章节编号块
- density: 5 条目 ≥60 字
- anti_pattern: 禁圆球编号、书法繁体、英文比中文抢眼
- description: 01 绪论 / 02 需求分析 / 03 系统设计与实现 / 04 系统测试 / 05 部署与总结。

### 03 · 章节扉页 01 绪论 (section / transition / transition)
- layout: 大数字 01 + 标题 + 子要点
- visual: L3 章节图标
- density: ≥60 字
- anti_pattern: 禁满版蓝红金、PART 01 泛滥、与封面雷同
- description: 第一章 绪论——研究背景、行业痛点与课题意义。

### 04 · 绪论：背景与意义 (content / supporting / valley)
- layout: 左大图+右侧文字（左 55% 背景痛点图，右文字卡）
- visual: L1 景区门票分销链路示意图（占左 55%），visual_role evidence
- density: 字数约 220 / 图 1 / 留白约 20%
- anti_pattern: 禁多卡横排、禁大留白撑版面
- description: 景区门票传统分销链路长、渠道库存不透明、对账慢——数据+判断：分销系统可统一渠道库存与结算，提升运转效率，课题具明确工程价值。

### 05 · 章节扉页 02 需求分析 (section / transition / transition)
- layout: 大数字 02 + 标题 + 子要点
- visual: L3 章节图标
- density: ≥60 字
- anti_pattern: 同上
- description: 第二章 需求分析——功能性需求、非功能性需求与核心数据实体。

### 06 · 需求分析：功能需求与核心实体 (content / supporting / valley)
- layout: 非对称双栏（左 40% 需求要点，右 60% 实体关系图）
- visual: Diagram(7 实体 ER 简图) L1（占右 60%），visual_role evidence
- density: 字数约 200 / 图 1 / 留白约 18%
- anti_pattern: 禁 N 卡片横排、禁 50:50 等分双栏
- description: 7 个核心实体（User/ScenicSpot/TourRoute/Product/Order/OrderItem/Comment）；功能含渠道管理、产品上架、下单出票、结算对账、评价；非功能含权限隔离(RBAC)、可观测。

### 07 · 章节扉页 03 系统设计与实现 (section / transition / transition)
- layout: 大数字 03 + 标题 + 子要点
- visual: L3 章节图标
- density: ≥60 字
- anti_pattern: 同上
- description: 第三章 系统设计与实现——总体架构、业务闭环、AI 智能模块。

### 08 · 系统设计：总体架构 (content / supporting / valley)
- layout: 上大图+下方卡片（上 60% 架构图，下 3 卡说明）
- visual: Diagram(分层架构) L1（占上 60%），visual_role anchor
- density: 字数约 180 / 图 1 / 留白约 15%
- anti_pattern: 禁等宽卡片横排顶替架构图
- description: 前端 Vue3+Vite+Element Plus；后端 Spring Boot3.5 + MyBatis-Plus + MySQL8；AI 微服务 FastAPI+ChromaDB+Ollama（nomic-embed-text + qwen2.5:7b-instruct）；网关内部令牌鉴权、降级兜底。

### 09 · 实现：业务闭环 (content / supporting / valley)
- layout: 流程时间轴（5 步节点串）
- visual: Diagram(时间轴) L1，visual_role evidence
- density: 字数约 180 / 图 1 / 留白约 18%
- anti_pattern: 禁散碎卡片堆、禁等宽四卡
- description: 渠道上架产品 → 用户下单(Order) → 生成票码(OrderItem) → 核销 → 结算单(SettlementBill)对账；M3/M4 完成订单-票码-结算闭环，验证 49 断言。

### 10 · 实现：AI 智能模块（亮点）(content / hero / peak)
- layout: 非对称双栏（左 50% AI 能力架构图，右 50% 能力+指标卡）
- visual: L1 AI 模块架构/流程图（占左 50%），visual_role anchor
- density: 字数约 200 / 图 1 / 留白约 15%
- anti_pattern: 禁 N 卡片横排、禁 L3 角标顶替 L1
- description: 四大能力——RAG 政策问答（ChromaDB 向量库）、NL2SQL 自然语言查数（sql_guard 9 条规则安全校验 47/47）、智能报告生成、对话助手；降级兜底 degraded=true 绝不抛 5xx。评测：NL2SQL 18/20=90%、注入防御 10/10=100%、RAG 15/20=75%（7b 模型忠实度局限，已知项）。

### 11 · 章节扉页 04 系统测试 (section / transition / transition)
- layout: 大数字 04 + 标题 + 子要点
- visual: L3 章节图标
- density: ≥60 字
- anti_pattern: 同上
- description: 第四章 系统测试——验证策略与评测结果。

### 12 · 系统测试：验证与通过率 (content / supporting / valley)
- layout: 图表+洞察（左 55% 通过率柱状图，右洞察卡）
- visual: Chart(各模块通过率柱状) L1（占左 55%），visual_role evidence
- density: 字数约 160 / 图 1 / 留白约 18%
- anti_pattern: 禁把核心数字塞进图表卡角落、禁等宽卡片装数据
- description: 端到端验证 M1–M5 断言合计 122/122（19+17+17+49+20）；AI 三道闸门 sql_guard 47/47、NL2SQL 90%、注入 100%、RAG 75%；数据落点：核心链路全绿，RAG 为模型能力上限下的已知项，已列优化路线。

### 13 · 章节扉页 05 部署与总结 (section / transition / transition)
- layout: 大数字 05 + 标题 + 子要点
- visual: L3 章节图标
- density: ≥60 字
- anti_pattern: 同上
- description: 第五章 部署运行与总结展望。

### 14 · 部署运行与总结展望 (content / supporting / valley)
- layout: 非对称双栏（左 45% 部署要点，右 55% 总结/展望）
- visual: L3 部署图标，visual_role atmosphere
- density: 字数约 200 / 留白约 18%
- anti_pattern: 禁大留白、禁装饰图凑版面
- description: 部署——Spring Boot 静态托管前端（无 nginx）、SpaWebConfig history 兜底、start-all 一键启动三服务；总结——完成需求到部署全链路；展望——RAG 引入 rerank/topK 与更优模型、渠道与报表扩展。

### 15 · 致谢 (ending / hero / peak)
- layout: 全屏视觉+大标题（延续封面深蓝体系）
- visual: L3 校徽/单位角标
- density: 字数约 30
- anti_pattern: 禁烟花、金装饰、印章
- description: 感谢各位评委老师，恳请批评指正。

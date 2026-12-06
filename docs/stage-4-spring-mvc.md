
# Stage 4 · Spring MVC、REST 与事务

## Part 1 · 技术知识

- **必须背诵**。Spring MVC 的前端控制器 DispatcherServlet 接收 HTTP 请求。HandlerMapping 查找处理方法，HandlerAdapter 解析请求参数并调用方法，HttpMessageConverter 负责 JSON 转换。异常交给 HandlerExceptionResolver。REST API 用 URI 标识资源，并通过 HTTP 方法、状态码和表示形式表达操作结果。
- **必须理解**。@RestController 返回响应体，@RequestBody 把 JSON 反序列化，@Valid 触发 DTO 校验，@RestControllerAdvice 提供统一出错响应。ProblemDetail 表达 HTTP 错误，适合与业务 DTO 分开使用。
- **必须背诵**。Spring 事务通常通过 AOP 代理拦截对 Bean 公共方法的调用，事务管理器绑定当前线程的连接。MyBatis 的 SqlSessionTemplate 使用同一个事务上下文，正常返回后提交，运行时异常默认回滚。同类内部直接调用通常不经过代理。声明式事务不是用 Java synchronized 模拟数据库事务。
- **必须理解**。SELECT … FOR UPDATE 是锁定读。在本项目里，账户行锁串行化同账户组卷确认，试卷行锁串行化同一卷正式评分。READ COMMITTED 下，拿锁后可读取前一事务已提交的值。主键仍是最终的数据完整性约束。
- **独立面试知识**。REQUIRES_NEW、嵌套事务、分布式会话、事务消息、OAuth 2.0 未在本阶段使用。具体配置签名留有印象。

## Part 2 · ReviewSystem 项目实践

| 文件 | 职责 |
|---|---|
| AccountController、SessionAccess、SessionState | 注册、登录、退出、账户身份、会话内的待确认预览 |
| CatalogController、QuestionBankApplicationService | 查询知识点和管理共享题库 |
| PracticeController | 设置、预览、确认、导出、评分和旧卷入口 |
| WebConfiguration、ApiExceptionHandler | 写请求头校验、禁止缓存、统一问题响应 |
| PracticeApplicationService | 编排组卷与评分、事务、历史回放和个人薄弱程度查询 |
| LocalAccountService、StatisticsService、PaperFileWriter | 复用账号摘要、错题池更新与纯文本渲染 |
| pom.xml、application.properties | Web、Validation 和会话配置 |
| ReviewApiIntegrationTest | 使用内嵌 Tomcat 和真实 MySQL 测试 HTTP、并发与事务 |

改造前，CLI 决定当前账户，直接从 JSON 工作区读取试卷、成绩和设置。改造后，会话提供账户名，Controller 将经过校验的输入交给应用服务，由 MyBatis 仓库按账户读写 MySQL。领域对象、抽题策略和评分计算仍由原业务类负责。

### 预览和确认链

HTTP → DispatcherServlet → PracticeController → SessionAccess → PracticeApplicationService.preview → 读取设置、现有卷号和历史 → StatisticsService 回放薄弱值、错题池 → PaperService.preview → QuestionWeightCalculator → RouletteWeightedSelectionStrategy → 返回实际题量和令牌。确认时 Controller 根据令牌取服务器预览，Spring 事务代理 → 锁账户行 → 检查待分配卷号 → PaperService.confirmGeneration → MyBatisPaperRepository.insert → INSERT 卷头和逐题快照 → COMMIT。取消和预览都不写试卷。另一个会话如果提前确认了同一个账户的新卷，旧预览会收到 409。

### 评分和统计链

HTTP 正式提交 → PracticeController → Spring 事务代理 → 锁试卷行 → 查询已有成绩 → PaperRepository 读取快照 → 校验题号 → GradingService 自动评分 → 校验主观自评 → MyBatisWorkspaceStore 保存总分和明细 → COMMIT。并发重试返回已保存成绩。下一次查询薄弱程度或组卷时，再按账户和试卷编号读正式成绩，缺少逐题明细的历史记录不会进入回放。统计没有独立写入事务。

### 数据库交互与局限

卷号在账户锁内按 MAX + 1 计算，适合当前保留每账户编号的规模。同账户写卷会串行。试卷快照和正式成绩分别作为聚合保存。请求 DTO 限制题量和文本长度，跨表约束继续由数据库保护。自评预览允许查看答案，保持个人复习场景。服务默认只监听本机，账号、题库和历史属于本地信任范围，注册用户共享管理题库的权限。HTTP 会话和待确认预览在单进程内存中，服务重启后需要重新登录。练习历史较多时会产生多次数据库查询，可按读取量评估批量读取及派生状态的必要性。

## Part 3 · 面试与闭卷复述

1. **请求怎么到 Controller？** DispatcherServlet 接收请求，HandlerMapping 定位方法，HandlerAdapter 解析参数，HTTP 消息转换器处理 JSON，再调用 Controller。
2. **参数校验和唯一约束为什么都需要？** DTO 校验表达输入规则，数据库约束保护最终状态。并发下，两个请求可能同时通过查询校验，唯一主键依然只允许一条记录。
3. **追问，成绩明细失败时总分会不会留下？** 不会。两类 INSERT 在同一个 Spring 事务、同一数据库连接上运行。测试用临时触发器让明细失败，再用 API 验证总分也不存在。
4. **为什么先锁试卷再查询成绩？** 让同一卷的正式保存串行，后来的请求能直接读取前一次结果。复合主键仍防止绕过服务的重复插入。
5. **为什么不把 Controller 上的事务跨越用户自评？** 用户交互可能很长。评分预览只读，确认是短事务，校验并最终保存。数据库行锁不会在两个 HTTP 请求间持有。
6. **追问，@Transactional 标在 private 方法上会怎样？** 普通代理模式下这类调用无法由外部代理拦截。本项目把事务放在由 Controller 调用的公共应用服务方法。

闭卷任务是在纸上画两条链。先画预览、确认与卷号锁，再画正式评分、回滚、重试和历史回放。合上文档后说明 400、401、404、409 各对应哪个实际分支。

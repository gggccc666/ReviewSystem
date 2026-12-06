
# Stage 2 · JDBC 到 MyBatis

## Part 1 · 技术知识

**必须背诵**。MyBatis 是 SQL 映射框架。应用提供 SQL，框架负责参数绑定、执行和结果映射。SqlSessionFactory 创建 SqlSession。后者持有一次工作会话，通常不跨线程共享。Mapper 接口由代理实现，方法名与 XML 节点 id 对应，namespace 是接口全名。

**必须理解**。MapperProxy 定位 MappedStatement，Executor 调度语句执行，StatementHandler 调用 JDBC，ParameterHandler 绑定参数，ResultSetHandler 组装结果。使用 #{} 时值作为 JDBC 参数。如果直接拼接用户字符串，会改变 SQL 结构。ResultType 告诉 MyBatis 创建何种结果对象。这里固定 SELECT 投影顺序，记录类和 KnowledgePoint 使用构造器映射。

**留有印象**。TypeHandler 负责 JDBC 与 Java 单值转换。本项目使用默认枚举处理器，选项和科目列表手动编解码为 JSON 列。动态 SQL、二级缓存是独立面试知识，此阶段使用固定 SQL，未开启跨会话缓存。

## Part 2 · ReviewSystem 项目实践

之前是 CLI → 业务接口 → JSON 或内存实现。此阶段新增业务接口 → MyBatis 仓库适配器 → Mapper → XML → JDBC → MySQL。通过真实数据库测试运行新路径，旧 CLI 作为旧版入口保留。下一阶段由 Spring 接管 Mapper 和组件装配。

| 文件 | 职责 |
|---|---|
| pom.xml | 新增 MyBatis 核心库，继续使用 Connector/J |
| ReviewMapper.java / ReviewMapper.xml | 定义参数、返回行与 SQL。XML 与接口位于同名 classpath 路径 |
| MyBatisKnowledgeRepository / MyBatisQuestionRepository | 复用 Repository 接口，查询结果重新经过领域构造器或工厂 |
| MyBatisPaperRepository | 按账户保存卷头与快照，按题号还原整张试卷 |
| MyBatisWorkspaceStore / JsonColumns | 按账户读取和写入凭据、设置、成绩与逐题得分 |
| MyBatisPersistenceTest | 在空测试库迁入实际 JSON，验证映射、题库修改和账户隔离 |

一次试卷读取的完整调用链是 PaperRepository.findById → ReviewMapper.paperId 和 snapshots → Mapper 代理 → XML SQL → PreparedStatement → MySQL → SnapshotRow → PaperQuestion 和 Paper。写入在同一 SqlSession 下执行卷头 INSERT 和逐题 INSERT，调用者负责 commit。JsonColumns 读取选项后交给领域对象复制，避免泄漏可变引用。

测试将 REVIEW_MAPPER_TEST_URL 指向按 Stage 1 初始化的空测试库，并复用 REVIEW_DB_USER 和 REVIEW_DB_PASSWORD。它使用真实 MySQL，验证 ENUM 名称、JSON 列、中文、复合键、快照和无明细的旧成绩。批量查询与批量写入是数据量扩大后的优化点。目前服务会按题访问知识点、按卷回放成绩，应先观察查询次数再决定如何改造。

## Part 3 · 面试与闭卷复述

1. **Mapper 没有实现类为什么能调用？** MyBatis 创建代理并在调用时找到 namespace 加方法名对应的映射语句。随后仍通过 JDBC 访问数据库。
2. **追问，如何避免绕过领域不变式？** 先读取存储行，再调用现有 Question 工厂。构造器继续验证编号、分值和选择题答案是否在选项内。
3. **SqlSessionFactory 与 SqlSession 的生命周期？** 工厂通常与应用同寿命，会话按一次事务或工作单元使用。普通 SqlSession 不应在多个线程间共享。
4. **一次 SQL 语句成功等于整张试卷保存成功吗？** 只有同一事务提交后才成立。题目明细失败时应回滚卷头。

闭卷从 PaperService 讲到 JDBC 的 PreparedStatement，并指出哪些类由框架代理、哪些对象由项目自己创建。


# Stage 1 · MySQL 表结构与迁移

## Part 1 · 技术知识

- **必须背诵**。主键唯一标识一行。外键要求引用的父记录存在。唯一约束用于保护业务唯一性。InnoDB 的事务把同一次导入的多条 DML 作为一个整体提交或回滚。
- **必须理解**。Java 通过 Connector/J 注册 JDBC 驱动。DriverManager 获取 Connection，PreparedStatement 绑定参数，executeUpdate 发送 DML。try-with-resources 在退出作用域时关闭语句和连接。DDL 初始化单独执行，因为 MySQL DDL 可能隐式提交。
- **留有印象**。setAutoCommit、commit、rollback、setObject 的具体签名。SHOW CREATE TABLE 和 EXPLAIN 可用来查看约束和执行计划。

## Part 2 · ReviewSystem 项目实践

改造前，CLI 直接读取共享题库以及各用户的 JSON 工作区。本阶段新增离线导入链路，CLI 仍可在原文件上运行。

| 文件 | 职责 |
|---|---|
| src/main/resources/db/schema.sql | MySQL 8.0.16+ 的表、主外键、检查约束及索引 |
| JsonToMysql.java | 复用题库读取器、领域模型和成绩读取器，在单个 JDBC 事务内导入 |
| pom.xml | 加入运行时 Connector/J |
| JsonToMysqlIntegrationTest.java | 真 MySQL 下验证实际样本、重复导入和外键 |

运行时调用链为 main → DriverManager → importData → JSON reader 和领域校验 → PreparedStatement → InnoDB → commit。出错由 importData 回滚，main 关闭独占连接。先初始化空库，再冻结旧版写入并导入一次。重复导入会触发唯一冲突并整体回滚。

实际数据包含两份无账户归属的旧试卷。一份有逐题得分，另一份只有总分，两者均缺少提交时间。根目录记录放在保留的 @legacy 命名空间。用户工作区使用 (owner, paper_id) 主键，因此不同账户可以各有一份 1 号试卷。试卷快照指向试卷，保留原题号、原知识点编号和内容，即使题库记录变化。逐题得分同时引用成绩与对应快照题；最高可得分跨行约束由应用校验。没有为薄弱程度、错题池单独建表，因为当前程序按正式成绩回放。同一份新旧成绩都能按现有规则还原。

题库选项、快照选项、科目顺序作为 JSON 值保存。它们随父对象整体读写，本版本没有按选项内容过滤的 SQL。科目与章节使用区分大小写和尾部空格的二进制排序规则，符合现有 Java 字符串匹配。导出的 TXT 文件留在原目录，导入只处理持久化业务记录。用户凭据摘要只在本地迁移。数据库密码从环境变量读取。

初始化示例，在 mysql 客户端中执行，用户名和权限按本机配置。

```sql
CREATE DATABASE review_system CHARACTER SET utf8mb4;
USE review_system;
SOURCE src/main/resources/db/schema.sql;
```

从项目根目录设置 REVIEW_DB_URL、REVIEW_DB_USER、REVIEW_DB_PASSWORD，例如 URL 为 jdbc:mysql://127.0.0.1:3306/review_system。然后运行：

```powershell
mvn compile dependency:copy-dependencies -DincludeScope=runtime
java -cp "target/classes;target/dependency/*" reviewsystem.infrastructure.migration.JsonToMysql data
```

局限性是工具针对空库的一次导入，不提供双写、增量同步或自动合并。迁移前应备份旧文件。集成测试环境变量 REVIEW_IMPORT_TEST_URL 只能指向初始化后的空测试库。

## Part 3 · 面试与闭卷复述

1. **主键和唯一索引区别？** 主键一张表一组且列不可空。唯一约束可有多组，MySQL 对允许 NULL 的唯一列允许多行 NULL。本项目用复合主键限制每个账户的卷号唯一。
2. **为何快照不外键绑定题库？** 快照记录出卷时的事实，题库的可用性和内容有独立生命周期。快照仍用复合外键归属试卷。
3. **追问，事务能把建表和导入一起撤销吗？** 此处不能依赖这一点。建表与 DML 导入是两个步骤，失败回滚导入数据。重复执行需使用空库。
4. **索引的代价？** 读路径可少扫描行，写入需要维护索引并占额外空间。项目按科目、章节与题型、启用状态设计索引，具体执行计划还要用 EXPLAIN 验证。

闭卷画出 account → paper → paper_question，以及 grading_result → grading_score 的键，解释为什么两个账户都能有 1 号卷。再口述一次成功导入和重复导入的事务流程。

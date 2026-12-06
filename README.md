# ReviewSystem · Spring Boot + MyBatis + MySQL

ReviewSystem 是面向本地复习的练习系统。数据库版保留 V1.0 的混合加权抽题、科目轮换、快照评分、逐题成绩、薄弱程度和错题池。

## 1. 初始化空数据库

准备 JDK 17、Maven 3.6.3+、MySQL 8.0.16+。从项目根目录启动 MySQL 客户端，用有建表权限的账号执行：

```sql
CREATE DATABASE review_system CHARACTER SET utf8mb4;
USE review_system;
SOURCE src/main/resources/db/schema.sql;
```

应用运行账户只需要该库的 SELECT、INSERT、UPDATE 权限。密码留在本机环境变量中。应用启动不会自动执行 DDL。

## 2. 导入原来的数据

退出旧版 CLI，备份旧 data 目录。从根目录打开 PowerShell 7，配置本地连接并执行：

```powershell
$env:REVIEW_DB_URL = 'jdbc:mysql://127.0.0.1:3306/review_system'
$env:REVIEW_DB_USER = Read-Host 'MySQL 用户'
$env:REVIEW_DB_PASSWORD = Read-Host 'MySQL 密码' -MaskInput
mvn compile dependency:copy-dependencies -DincludeScope=runtime
java -cp "target/classes;target/dependency/*" reviewsystem.infrastructure.migration.JsonToMysql data
```

末尾的 data 可以替换为旧数据备份的目录。只迁移到空库。旧账户带原密码摘要迁移，可用原密码登录；账户文件和用户工作区应保存在本地，只有公共样本 JSON 随仓库分发。未归属试卷可从只读归档查询。有总分但没有明细的旧成绩仍可查询。原 TXT 答题文件留在原目录。

## 3. 启动服务

```powershell
mvn spring-boot:run
# 或先打包，再单独运行
mvn package
java -jar target/review-system-1.0-SNAPSHOT.jar
```

在另一个 PowerShell 窗口中操作本地 HTTP 服务：

```powershell
$base = 'http://127.0.0.1:8080/api'
$headers = @{ 'X-Review-Request' = '1' }
$credentials = @{
    username = 'demo_user'
    password = Read-Host '新账户密码（至少 8 位）' -MaskInput
} | ConvertTo-Json
Invoke-RestMethod "$base/accounts" -Method Post -Headers $headers -ContentType 'application/json' -Body $credentials
Invoke-RestMethod "$base/session" -Method Post -Headers $headers -ContentType 'application/json' -Body $credentials -SessionVariable session
$preview = Invoke-RestMethod "$base/paper-previews" -Method Post -Headers $headers -ContentType 'application/json' -Body '{"type":"FILL_BLANK","count":1}' -WebSession $session
$confirm = @{ previewToken = $preview.previewToken } | ConvertTo-Json
$paper = Invoke-RestMethod "$base/papers" -Method Post -Headers $headers -ContentType 'application/json' -Body $confirm -WebSession $session
$paper
$grading = @{ answers = @{ '1' = '' }; selfScores = @{} } | ConvertTo-Json -Depth 4
Invoke-RestMethod "$base/papers/$($paper.paperId)/result" -Method Post -Headers $headers -ContentType 'application/json' -Body $grading -WebSession $session
Invoke-RestMethod "$base/me" -WebSession $session
```

查看完整 [API 文档](docs/api.md) 和 [核心业务调用链](docs/stage-4-spring-mvc.md)。

## 4. 运行测试

mvn test 执行原有单元测试。要同时运行 4 项真实 MySQL 集成测试，分别创建四个空测试库，向每个库执行 schema.sql 后，设置以下四个 JDBC URL。它们必须指向独立测试库，每次重跑用全新的库。数据库用户名和密码共用 REVIEW_DB_USER、REVIEW_DB_PASSWORD。API 测试需要可在测试库中创建和删除触发器，以验证事务回滚。

| 环境变量 | 验证 |
|---|---|
| REVIEW_IMPORT_TEST_URL | 旧数据导入、外键、重复导入回滚 |
| REVIEW_MAPPER_TEST_URL | Mapper、JSON 列、账户与试卷隔离 |
| REVIEW_SPRING_TEST_URL | Spring 容器装配和现有业务服务的 SQL 调用 |
| REVIEW_API_TEST_URL | 真 HTTP、会话、快照评分、并发重试及事务回滚 |

## 5. 分阶段学习

| 阶段 | 学习文档 |
|---|---|
| Stage 1 | [MySQL 表设计、主外键、索引与 JDBC 迁移](docs/stage-1-mysql.md) |
| Stage 2 | [从 JDBC 到 MyBatis Mapper 与 XML 映射](docs/stage-2-mybatis.md) |
| Stage 3 | [Spring IoC、构造器注入、Bean、自动配置](docs/stage-3-spring-boot.md) |
| Stage 4 | [Spring MVC、REST、事务、AOP 与异常处理](docs/stage-4-spring-mvc.md) |

用 git log --oneline 查看四个阶段的提交。用 git diff <上阶段提交> <本阶段提交> 跟读变更，或用 git worktree add --detach <学习目录> <提交> 单独运行某一阶段。先按技术知识和项目实践各讲一遍，再闭卷复述文档末尾的面试题与连续追问。

---

# 附录 · V1.0 本地命令行

当前代码是 Java 17 + JSON 的本地命令行版本。在项目根目录打开 PowerShell，执行以下命令。

```powershell
mvn test
mvn compile dependency:copy-dependencies -DincludeScope=runtime
java -cp ".\target\classes;.\target\dependency\*" reviewsystem.cli.ReviewApplication
```

## 完成一次练习

1. 在启动菜单输入 2 注册（用户名 3～32 位，密码 8～128 个字符），再输入 1 登录。进入个人主页后输入 2，输入 FILL_BLANK 1，再输入 y。记下试卷 ID。
2. 输入 4 并填写试卷 ID。到 data/users/<用户名>/exports/<试卷 ID>/ 查看 paper.txt，并把答案写到 submission.txt 的对应题号后面。保留 PaperID 和所有题号行。
3. 输入 5 并填写试卷 ID。客观题自动算分并显示逐题答案和解析。主观题按终端显示的参考答案和题库解析自评，直接回车可以结束且不保存本次成绩。完成自评后输入 y 保存正式成绩。
4. 个人主页输入 6，查看按薄弱程度排序的知识点。再次组卷时，程序从 data/users/<用户名>/results 下读取正式成绩。得分偏低的知识点会增加后续抽到相关题目的机会。

## 从哪里读代码

- ReviewApplication 负责启动、菜单输入和输出。先从 main 顺着菜单选项阅读。
- PaperService 负责组卷。预览先选题，确认后才保存试卷。试卷快照保存原始题目和答案，评分时仍能对应到当时那份试卷。
- GradingService 计算客观题得分。StatisticsService 用试卷题号连接逐题得分和知识点。
- JsonPaperRepository 和 JsonGradingResultRepository 负责读写 JSON。历史成绩只有总分时，程序保留总分，但跳过该成绩的知识点统计。
- 薄弱值范围为 0 到 10。初始值为 5，每份正式成绩将旧值与本卷得分率推导出的目标值按 3:1 混合。暂按试卷 ID 顺序回放，最高值代表最薄弱。

## 当前范围

每个账户有自己的试卷、答题文件和成绩。启动菜单的「查看旧记录」可查询升级前的试卷和正式成绩。个人主页的 0 返回登录菜单。终端输入的密码会显示，账户文件保存随机盐和密码摘要。知识点和题库由 data 下的 JSON 提供。

## 查询知识点与管理题库

登录后输入 1，填写科目和章节。章节留空会列出整个科目。结果中的数字是录入题目时用到的知识点 ID。

个人主页输入 7 进入题库菜单。先用列表查看已用题目 ID，录入时填写新的正整数 ID。修改时重新填写整道题。删除要输入 y 确认，停用后的题目仍可查看，但会退出后续组卷。各账户共用 data/question.json，个人试卷仍保存生成当时的题目和答案。

## 设置混合练习

个人主页输入 8，依次填写各题型题量、错题百分比、科目全名，以及是否轮换。例如 2 2 1 50 表示选择题 2 道、填空题 2 道、主观题 1 道，目标错题比例为 50%。设置保存在账户目录中。

组卷时选 2 后直接回车使用设置，也可以输入单个题型和题量。指定多个科目且关闭轮换时，每种题型尽量均分给指定科目。启用轮换时，根据下一份试卷的编号选择一个科目，确认保存才推进编号。题量不足会显示实际题量。本卷一题也抽不到时，可调整设置，或者先生成一份单题型试卷继续轮换。

错题来自编号最高且包含该题的正式试卷，未得满分的题纳入错题池。按题型和科目对错题数量取整，某一类不足时由另一类补齐。

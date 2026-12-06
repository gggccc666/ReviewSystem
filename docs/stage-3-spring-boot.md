
# Stage 3 · Spring Boot 与 IoC

## Part 1 · 技术知识

**必须背诵**。IoC 把对象创建和依赖装配交给容器。DI 是容器把依赖交给对象的方式。默认单例表示每个容器同一 Bean 定义通常只有一个实例。构造器注入把必需依赖声明在签名中，便于用 final 字段表示稳定的依赖关系。

**必须理解**。ApplicationContext 读取配置并注册 BeanDefinition，实例化 Bean、注入依赖，再经由 BeanPostProcessor 执行初始化前后处理，容器关闭时调用销毁回调。自动配置按类路径、已有 Bean 和配置条件决定是否提供默认组件。@SpringBootApplication 组合配置、组件扫描和自动配置，@MapperScan 注册 Mapper 代理，@Bean 明确供应现有 Java SE 业务类。

**留有印象**。其他 Bean scope、Aware 扩展点及 BeanFactoryPostProcessor 的具体接口是独立面试知识。本项目使用默认单例和构造器注入。

## Part 2 · ReviewSystem 项目实践

| 文件 | 职责 |
|---|---|
| ReviewServer.java | 启动 Spring 容器，扫描 Mapper |
| ReviewConfiguration.java | 构造器注入旧业务类和数据库仓库 |
| AccountPaperServices.java | 每次根据账户构造 PaperService，复用共享无状态组件 |
| application.properties | 从环境获取数据源配置，禁用应用自动建表 |
| pom.xml | Boot 父 POM、打包插件、MyBatis Starter，输出 Java 17 字节码 |
| SpringWiringTest.java | 用真实 MySQL 验证 Spring 装配、查询和业务预览 |

之前由 CLI 手动 new 对象，Stage 2 的测试手工创建 SqlSessionFactory。现在启动链是 ReviewServer → SpringApplication → 自动配置 DataSource、SqlSessionFactory、SqlSessionTemplate → MapperScan → ReviewConfiguration → Repository 和业务组件。运行链是 AccountPaperServices.forOwner → PaperService.preview → QuestionService / Repository → MyBatis 代理 → SqlSessionTemplate → JDBC → MySQL。

账户标识作为每次调用的值传递，不写入共享 Bean 的字段。Boot Starter 管理会话工厂与连接池，原有领域模型与抽题策略仍是普通 Java 类。SpringWiringTest 使用 REVIEW_SPRING_TEST_URL 指向按 Stage 1 初始化的空测试库，并使用 REVIEW_DB_USER 和 REVIEW_DB_PASSWORD。本阶段的应用是非 Web 容器，测试通过运行 Spring 上下文执行数据库读链。HTTP 与应用级事务在下一阶段接入。

## Part 3 · 面试与闭卷复述

1. **IoC 与 DI 的关系？** IoC 是对象创建和装配控制权的转移，DI 是注入依赖的实现方式。
2. **@Bean 和 @Component 有何区别？** @Bean 通过配置方法返回对象，可接入普通 Java 类。@Component 由扫描发现类型，再由容器调用构造器。
3. **追问，启动了容器就一定连接成功吗？** 连接池和许多组件可能延迟到第一次需要连接时才工作，项目用真实查询验证。
4. **单例 Bean 就线程安全吗？** 单例只是实例数量约定。多个请求共享它时，不能用实例字段承载当前账户等请求状态。

闭卷从 SpringApplication.run 讲到 SQL，依次标出组件扫描、自动配置、显式 Bean 装配与 Mapper 代理的职责。

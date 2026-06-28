# 银行交易流水安全分析与可配置风控平台

面向银行科技岗简历项目的全栈最小可用版本。项目聚焦安全 SQL 查询、字段级脱敏、可配置风控规则、风险事件处置闭环和审计留痕，刻意避免堆砌 Flink、Neo4j 等难以扎实解释的组件。

## 文档导航

- [项目总览](docs/01-项目总览.md)
- [架构设计](docs/02-架构设计.md)
- [数据库设计](docs/03-数据库设计.md)
- [接口说明](docs/04-接口说明.md)
- [面试演示脚本](docs/05-演示脚本.md)
- [面试问答准备](docs/06-面试问答.md)
- [后续升级路线](docs/07-后续升级路线.md)

## 技术栈

- 后端：Java 21、Spring Boot 3、JdbcTemplate、JSqlParser
- 数据库：默认使用 H2 文件数据库，表结构兼容 PostgreSQL
- 前端：Vue 3、Element Plus、ECharts、Vite
- 认证与权限：轻量 JWT、基于角色的访问控制

## 核心功能

- 登录认证：`admin/admin123`, `analyst/analyst123`, `risk/risk123`, `auditor/auditor123`
- 安全 SQL 查询：仅允许单条 `SELECT`，拦截多语句和非白名单表
- 字段脱敏：分析员/风控人员查询身份证、手机号、账户号等字段时自动脱敏
- 查询审计：记录查询人、角色、原始 SQL、返回行数、耗时和失败原因
- 可配置规则：大额交易、高频交易、夜间交易、新户大额、黑名单命中
- 风险事件闭环：扫描生成事件，支持确认、误报、关闭和处理意见
- 看板图表：交易趋势、风险等级、规则命中、高风险账户

## 启动方式

### 后端

```powershell
cd "C:\Users\DELL\Documents\New project\bank-risk-platform\backend"
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot'
$env:MAVEN_HOME='C:\Users\DELL\Downloads\apache-maven-3.9.16-bin\apache-maven-3.9.16'
$env:Path="$env:JAVA_HOME\bin;$env:MAVEN_HOME\bin;$env:Path"
mvn spring-boot:run
```

后端地址：

```text
http://127.0.0.1:8080
```

H2 数据库控制台：

```text
http://127.0.0.1:8080/h2-console
JDBC URL: jdbc:h2:file:./data/bank-risk
用户名: sa
密码: 留空
```

### 前端

```powershell
cd "C:\Users\DELL\Documents\New project\bank-risk-platform\frontend"
npm install
npm run dev
```

前端地址：

```text
http://127.0.0.1:5173
```

## 可演示的 SQL 攻防样例

正常查询：

```sql
SELECT transaction_no, payer_account_no, payee_account_no, transaction_amount, transaction_time
FROM transaction_flow
ORDER BY transaction_time DESC
```

脱敏查询：

```sql
SELECT customer_no, customer_name, id_no, mobile
FROM customer_info
```

拦截多语句：

```sql
SELECT * FROM transaction_flow; DROP TABLE transaction_flow
```

拦截非 SELECT：

```sql
DELETE FROM transaction_flow
```

普通分析员拦截审计表：

```sql
SELECT * FROM operation_log
```

## 项目讲法

这个项目模拟银行内部数据分析师和风控人员的真实痛点：分析师需要查询交易流水但不能直接拿到敏感信息和写权限，风控人员需要动态调整风控阈值而不是每次改代码上线。因此系统重点实现两个核心模块：一是基于 SQL 语法树解析的安全查询引擎，只允许只读查询，并在服务端做字段级脱敏和越权拦截；二是可配置风控规则引擎，将大额交易、高频交易、黑名单命中等规则落库，触发后自动生成风险事件并进入处置闭环。项目体现了银行系统强监管、重审计、保守稳健的工程要求。

更完整的面试讲法见 [面试演示脚本](docs/05-演示脚本.md) 和 [面试问答准备](docs/06-面试问答.md)。

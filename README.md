# 植物百科全书 · Plant Encyclopedia

[English](README.en.md) | 简体中文

一个用 JSP + Servlet + JDBC 实现的植物信息管理系统。除了常规的增删改查，它还支持用一句自然语言去查询、录入和删除植物——描述交给大模型抽取成结构化的档案，再通过向量相似度在库里找最接近的记录。

## 功能

- **账号体系**：注册、登录，登录状态存在 Session 中，由过滤器拦截未登录访问。
- **植物管理**：新增、修改、删除、详情浏览。中文名与拉丁名查重，拉丁名格式校验，界门纲目科属种七级分类必填。
- **检索与浏览**：关键词模糊检索（中文名、拉丁名、俗名、科、属），分类条件过滤，界门纲目科属六级分类树点选。
- **图片**：上传后按拉丁名统一命名并转成 JPG，同名覆盖，保证一株一图。
- **AI 三件套**：自然语言查询、从一段描述生成待录入的档案、从一段描述里定位要删除的记录。所有 AI 操作都要用户二次确认后才落库。

## 技术栈

| 层 | 选型 |
|---|---|
| 页面 | JSP、原生 JS、jQuery（Ajax） |
| 接口 | Servlet 3.1（`javax.servlet`） |
| 业务 | Java Service，纯 JDBC |
| 数据库 | SQL Server（`mssql-jdbc`） |
| 大模型 | DeepSeek `deepseek-chat`（信息抽取） |
| 向量 | 硅基流动 `BAAI/bge-m3`（1024 维） |

## 快速开始

### 环境

- JDK 8 及以上
- **Tomcat 8.5 或 9**（必须是 `javax.servlet`；Tomcat 10+ 改为 `jakarta.servlet`，本项目无法直接编译）
- SQL Server 2019 及以上，或 Express 版
- 可访问 `api.deepseek.com` 与 `api.siliconflow.cn`

### 1. 建库

程序第一次拿到连接时会检查库和表，缺了就自己建，**这一步通常什么都不用做**。如果账号没有建库权限，用 SSMS 执行一次 `sql/plant_db.sql` 也一样。

### 2. 配置数据库连接

连接参数都在 `src/db.properties`，不用改 Java 代码：

```properties
db.host=localhost
db.port=1433
db.name=PlantDB
db.user=sa
db.password=123456
db.params=encrypt=false;
```

本机是默认实例、用 sa 的话，只需要把 `db.password` 改成自己的密码。同名环境变量（`DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD`、`DB_PARAMS`）优先级更高，部署时更安全。

编译时记得把 `src/db.properties` 复制到 `web/WEB-INF/classes/`，程序从 classpath 读它。

### 3. 填两个密钥

`src/util/ApiUtil.java`：

```java
// DeepSeek 对话密钥：https://platform.deepseek.com
private static final String DEEPSEEK_KEY = "";

// 向量服务密钥：https://cloud.siliconflow.cn（bge-m3 有免费额度）
private static final String EMBED_KEY = "";
```

也可以用环境变量 `DEEPSEEK_API_KEY`、`SILICONFLOW_API_KEY` 代替，代码留空时自动读取。**部署到公开仓库时建议使用环境变量，不要提交密钥。**

### 4. 编译部署

```bash
javac -encoding UTF-8 \
  -cp "web/WEB-INF/lib/servlet-api.jar:web/WEB-INF/lib/mssql-jdbc-13.6.0.jre8.jar" \
  -d web/WEB-INF/classes $(find src -name "*.java")
```

Windows 下 classpath 分隔符用 `;`。编译完成后把 `web` 目录部署到 Tomcat，访问 `http://localhost:8080/<context-path>/login.jsp`。

首次打开注册页创建一个账号即可，`dbo.[user]` 表里不含任何预置账号。

## AI 功能的实现路径

1. 用户输入一句描述，例如「高寒山地那种灰白色、珊瑚状的地衣」。
2. DeepSeek 把这句话整理成 JSON 档案：中文名、拉丁名、俗名、七级分类、分布地、习性。这一步只做信息抽取。
3. 程序把档案拼成固定格式文本，交给 bge-m3 生成 1024 维向量。
4. 与 `plant` 表每行的 `full_vec` 计算余弦相似度，先按分类层级圈定候选池，再取相似度最高的三条。
5. 录入和修改时会用同样的流程重新生成向量并写回 `full_vec`，新数据可以立刻被检索到。

模型始终不直接接触数据库：它只输出 JSON，校验、排序、过滤和写库都由 Java 完成。

## 目录结构

```
src/
  servlet/   接口层：登录、注册、植物增删改、分类数据、图片上传、AI 入口
  service/   业务层：PlantService，plant 表的全部读写与校验
  filter/    LoginFilter，未登录拦截
  util/      数据库连接、AI 接口、JSON、图片存储、输入校验
  db.properties  数据库连接参数，编译时复制进 classes
web/
  *.jsp      页面
  js/        公共脚本
  WEB-INF/   web.xml、lib、classes
sql/         建库脚本
```

## 已知限制

- 密码以明文存储，仅适合教学与演示；生产环境应改为加盐哈希（BCrypt、Argon2 等）。
- 向量维度固定为 1024。更换向量模型前必须确认维度一致，否则余弦相似度失去意义。
- 若沿用他人生成的 `full_vec`，建议用当前模型重新生成一遍，避免新旧向量口径不一致。

## 关于示例数据与图片

仓库只带表结构，不带植物记录和照片，`web/image/` 是空目录。上传的图片按拉丁名保存在这里；删除一条植物记录不会连带删除文件，需要手动清理。

新库是空的。进系统后先用「新增植物」录一条，检索、分类和 AI 问答就有数据可用了。

## 许可证

[MIT](LICENSE)

## 贡献

欢迎提 Issue 或 Pull Request。提交前请确保没有把密钥、数据库密码等敏感信息写进代码。

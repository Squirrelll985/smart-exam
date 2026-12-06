# 智考云 · 在线考试系统

11 月归档的网站项目教学版。

## 系统截图

**考试分析**

![考试分析](docs/screenshots/analysis.jpg)

**题库管理**

![题库管理](docs/screenshots/questions.jpg)

**AI 题目生成**

![AI 题目生成](docs/screenshots/ai-generate.jpg)

## 启动 Java 服务

使用 JDK 17 与 Maven，从仓库根目录执行。

创建教学库 smart_exam_course。使用 MySQL 客户端导入适用的建表脚本：database/schema.sql。默认库名由 DB_NAME 控制。

~~~powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = Read-Host "本地 MySQL 密码" -MaskInput
$env:JWT_SECRET = [Guid]::NewGuid().ToString("N") + [Guid]::NewGuid().ToString("N")
cd smartexam-server
$env:LLM_ENABLED = "false"
$env:DEMO_ACCOUNT_PASSWORD = Read-Host '设置本地教学账号密码' -MaskInput
mvn spring-boot:run
~~~

地址和端口见启动日志。

## 启动 Web 界面 smartexam-web

~~~powershell
cd smartexam-web
npm ci
npm run dev
~~~

浏览器打开前端命令打印的地址。与后端联调时参考前端代理配置。

公开版保留应用源码和可公开的结构文件。导入教学数据时请使用合成记录或有权公开的数据。

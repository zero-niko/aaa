# 图书管理系统 v1.1.0

面向高校院系图书室与中小型图书馆的借阅管理系统，Java 实现。按「表示层 — 业务层 — 数据访问层 — 模型层」四层组织，提供 Swing 桌面、Web 和控制台三种界面，支持读者自助借书、逾期自动提醒和站内消息中心。

默认使用嵌入式 H2 数据库，**解压即可运行，无需安装数据库**；改四行配置即可切换到 MySQL 8.0。

![主界面](shots/1-dashboard.png)

## 网页版与 EXE 同步

在同一台电脑上，推荐登录桌面版后点击右上角“打开网页版”。浏览器会打开本机端口并要求单独登录。该网页由桌面进程提供，关闭整个 EXE 后随之停止。使用免 JDK 包也能直接打开。

独立运行 run-web.cmd 或 run-web.bat 时，默认使用 8080 端口。相同 Windows 用户运行的新版 EXE、网页版、源码版、部署包和控制台共用 **%LOCALAPPDATA%\LibrarySystem\data\library.mv.db**。移动程序、重新解压或更换工作目录不会改变数据库位置。按 Win + R 输入 %LOCALAPPDATA%\LibrarySystem\data 即可打开。其他平台没有 LOCALAPPDATA 时使用用户主目录下的 .library-system/data。

新环境首次启动时自动创建数据库。升级旧安装前，请在所有程序关闭后备份旧 data 目录。需要导入旧数据时，只在目标文件不存在时复制已确认的 library.mv.db 到上述目录，避免覆盖已有数据。旧版各自的 data 目录不参与新版运行，不会自动合并。可用 LIBRARY_DATA_DIR 指向其他绝对目录，所有入口需保持环境变量一致。测试使用独立的内存库。自定义 MySQL 配置不受影响。

默认 H2 模式下，界面每 3 秒检测一次数据变更。编辑或输入时会暂缓刷新，关闭弹窗后再同步。不同电脑间不能靠拷贝库文件同步，可统一配置同一个 MySQL 数据库并手动刷新。备份前请关闭所有使用该库的程序。

## 封面和图书详情

在桌面版或网页版的馆藏列表里，单击任意图书查看封面、作者、简介、出版信息和可借情况。也可以从借阅记录、工作台或借阅排行点击书名。桌面版支持选中一行后按 Enter 查看，按 Esc 关闭。检索范围包括索书号。

管理员打开“新增图书”或“编辑图书”，可以补充简介、索书号、馆藏位置、语种、页数，并选择不超过 5 MB 的 JPG 或 PNG 封面。封面按比例缩放后保存在数据库，移动原图不影响显示。点击“恢复默认”再保存，会清除自定义封面。无图时使用系统按书名和作者排版的示意封面。示例书目附有自编简介，未知的编目信息显示“未著录”。

![图书详情](shots/6-detail.png)

旧版 H2 用户请先关闭程序并备份 data 文件夹。新版第一次打开旧库时自动添加字段和消息表，保留原有库存和借阅记录。旧版 MySQL 用户请按下文执行增量升级。

## 修改密码

管理员和读者登录后，在桌面版或网页版右上角选择“修改密码”，控制台选择菜单 7。输入当前密码，再输入两次相同的新密码。新密码至少 6 位，不能全为空白，也不能与当前密码相同。网页版修改成功后会退出该账号在当前服务器上的所有网页会话，需用新密码重新登录。

管理员新增读者时须设置初始密码并输入两次。编辑读者资料不会修改密码。

![修改密码](shots/8-password.png)

## 模糊查询

桌面版和网页版的“模糊匹配”开关默认开启。关闭后，输入内容须与书名、作者、出版社、ISBN 或索书号中的一个字段完整相同，忽略首尾空白和英文大小写，通配符按普通字符处理。切换后立即从第一页查询，重置时恢复开启。控制台查询时输入 n 可关闭模糊匹配。

输入部分书名、作者、出版社、ISBN 或索书号后按回车即可检索。英文不区分大小写，书名支持按顺序跳字。空格分开的词必须同时命中同一本书，可以分属不同字段。

| 输入 | 匹配示例 |
|---|---|
| 红梦 | 《红楼梦》 |
| JAVA思想 | 《Java 编程思想》 |
| 曹雪芹 红楼 | 作者和书名组合查询 |
| 978-7-111-21382-6 | 忽略 ISBN 中的连字符和空格 |
| 红?梦 | 问号匹配任意一个字符 |

输入星号或问号时，系统按完整通配符表达式查询。例如 java* 表示以 java 开头。借阅时如果多本书符合条件，请使用完整 ISBN 进行区分。

## 自助借书与消息提醒

读者登录后可在“图书查询”里打开图书详情并点击“借阅此书”，网页版还可以直接点击列表中的“借阅”按钮；桌面版“借阅中心”也提供输入 ISBN 或书名的自助借书表单。借阅人始终是当前登录读者，前端不传也不能指定读者编号。管理员原有代借入口保持不变。

控制台自助借书时，输入 y 或 Y 确认，直接回车取消。读者只能归还自己的借阅，管理员可代还。在借记录按当天计算罚金，历史记录显示归还时的结算金额。

读者借阅、归还、续借等操作不再使用浏览器顶部原生 `confirm` 或系统默认确认框：网页版使用页面内居中的确认弹窗，桌面版使用统一的 `ConfirmDialog`，都会显示相关信息和“取消 / 确定”按钮。管理员删除图书、启用或停用读者账号也使用同一套确认交互。

借阅成功、归还成功都会写入一条站内消息。后台定时任务每 60 秒扫描一次：把已过应还日期的记录置为逾期，并为每条逾期记录生成一次“图书逾期提醒”。消息的 bizKey 内含记录号和应还日期，由数据库唯一约束兜底去重，因此多个客户端同时运行、重复扫描也不会重复发消息。

读者在桌面版或网页版都能进入“消息中心”，查看未读角标、按未读筛选、逐条标记或全部标为已读。借阅上限、重复借阅、库存原子扣减、借阅人角色等规则仍统一由 `BorrowService` 校验，界面只负责调用和渲染。

## 功能

| 模块 | 内容 |
|------|------|
| 登录鉴权 | 管理员 / 读者两种角色；密码 SHA-256 加盐存储；图形界面下连续 5 次失败锁定 5 分钟 |
| 图书管理 | 多条件检索（书名 / 作者 / 出版社 / ISBN），支持 `*` `?` 通配符；增删改查；库存校验 |
| 借阅办理 | 管理员代借、读者自助借书；还书、续借；借阅上限校验；重复借阅拦截；原子扣减库存 |
| 消息中心 | 借阅 / 归还回执，逾期自动提醒；未读角标、未读筛选、单条已读、全部已读 |
| 读者管理 | 读者检索、新增、启用 / 停用、设置并确认初始密码 |
| 统计报表 | 借阅排行、分类统计、逾期清单、罚金计算（每日 0.2 元，封顶 20 元） |

## 技术栈

- JDK 17 及以上（开发与验证使用 JDK 25）
- Swing（界面全自绘，图表零第三方依赖）
- JDBC + `PreparedStatement`，无 ORM、无连接池
- H2 2.2.224（默认，MySQL 兼容模式）/ MySQL 8.0（可选）
- 构建：`javac` 直编或 Maven

## 目录结构

```text
图书管理系统/
├── run.cmd                     # 一键编译并启动（Windows）
├── pom.xml                     # Maven 配置
├── lib/                        # 离线依赖，无 Maven 也能编译
│   ├── h2.jar
│   └── mysql-connector-j.jar
├── sql/
│   ├── schema-mysql.sql        # MySQL 建库建表
│   ├── init-mysql.sql          # MySQL 初始数据
│   ├── upgrade-catalog-mysql.sql   # 旧库补充图书字段
│   ├── upgrade-message-mysql.sql   # 旧库增加消息表
│   └── demo-data-mysql.sql     # 可选演示借阅记录
├── src/main/java/com/hznu/library/
│   ├── Main.java               # 入口
│   ├── entity/                 # Book、User、Admin、Reader、BorrowRecord、Message…
│   ├── dao/                    # BaseDao 与五个子接口，impl/ 下是 JDBC 实现
│   ├── service/                # BookService、UserService、BorrowService、MessageService…
│   ├── ui/swing/               # 主窗口、登录、页面、对话框、Theme、Widgets
│   ├── ui/console/             # ConsoleApp 控制台界面
│   ├── util/                   # DBUtil、PasswordUtil、LikePattern、InputUtil
│   └── exception/              # BizException、DataAccessException
├── src/main/resources/
│   ├── db.properties           # 连接配置（默认 H2，可切 MySQL）
│   ├── schema-h2.sql           # 嵌入式库建表
│   ├── init-h2.sql             # 嵌入式库初始数据
│   └── upgrade-message-h2.sql  # 嵌入式旧库增加消息表
├── test/
│   ├── SmokeTest.java          # 116 项业务规则冒烟测试
│   └── UiShot.java             # 界面离屏截图（开发自检）
└── shots/                      # 界面截图
```

## 快速开始

### 方式一：双击 `run.cmd`（Windows，最省事）

每次运行自动重新编译，编译失败时停止启动。首次打开会在下文说明的共享目录中自动创建数据库。

- run.cmd 启动桌面版
- run.cmd --console 启动控制台
- test.cmd 运行 116 项业务测试

### 方式二（仅编译）

在项目目录运行 compile.cmd。

### 方式三：Maven

```bash
mvn clean package
java -jar target/library-system-1.0.0.jar
```

注意：`pom.xml` 没有配置 shade / assembly 插件，打出的 jar 不含依赖，直接 `java -jar` 会提示驱动缺失。若要单文件分发，先加 `maven-shade-plugin`，或在 `MANIFEST` 里补 `Class-Path`。

## Web 版（浏览器访问）

除了 Swing 桌面版与控制台版，项目还有一套网页版：JDK 自带的 `HttpServer` 提供 JSON 接口，前端是一个单页应用，**零第三方依赖**，不用装 Tomcat。

### 启动

```bat
run-web.cmd            :: 默认 http://localhost:8080，会自动打开浏览器
run-web.cmd 8081       :: 端口被占用时换一个
```

默认使用 H2 自动混合模式，可以和 EXE 同时运行。网页服务启动成功后才会尝试打开指定端口。

浏览器打开 `http://localhost:8080`，账号与桌面版相同（`admin / 123456`、`R001 / 123456`）。

### 结构

| 位置 | 作用 |
|------|------|
| `web/WebServer.java` | 路由、会话、JSON 序列化、静态资源托管 |
| `web/Json.java` | 极简 JSON 构造与解析，不引 Jackson |
| `resources/web/index.html` | 页面骨架（登录页 + 侧边导航 + 内容区） |
| `resources/web/app.css` | 视觉规范，配色与文档一致（主色 `#1565C0`） |
| `resources/web/app.js` | 页面渲染与交互（读者端含消息中心） |

### 接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/login` | 登录，返回用户信息并种下 `LIB_TOKEN` Cookie（30 分钟） |
| GET | `/api/dashboard` | KPI、最近借阅、近 7 日借阅量、逾期提醒 |
| GET | `/api/books` | 检索图书，支持 `keyword`、`categoryId`、`onlyAvailable`、`page` |
| POST | `/api/books/save`、`/api/books/delete` | 新增 / 修改 / 删除（管理员） |
| GET | `/api/borrows?scope=active\|mine\|overdue` | 借阅记录 |
| POST | `/api/borrows/borrow`、`/return`、`/renew` | 管理员代借、归还、续借 |
| POST | `/api/borrows/self` | 读者自助借书，借阅人取自登录会话 |
| GET | `/api/messages?unread=1` | 当前用户的消息列表，服务端只返回本人消息 |
| GET | `/api/messages/unread` | 当前用户的未读消息数 |
| POST | `/api/messages/read`、`/api/messages/read-all` | 单条标为已读、全部标为已读 |
| GET | `/api/readers`、POST `/api/readers/save`、`/toggle` | 读者管理（管理员） |
| GET | `/api/stats` | 借阅排行、分类占比、逾期清单 |

设计上仍是四层：`WebServer` 只做「解析请求 → 调 Service → 写 JSON」，业务规则一行都没搬进 Web 层，与 Swing 版共用同一套 `BookService` / `BorrowService` / `MessageService` / `UserService`。会话只存在进程内存里，服务重启后需要重新登录，这是有意的简化——课程项目不引 Redis，也不写 token 表。

## 部署到其他机器

已提供两个打包好的部署包，拷走解压即用，不需要重新编译。

| 包 | 环境要求 | 说明 |
|----|---------|------|
| `图书管理系统-v1.1.0-部署包.zip` | 目标机需 JDK 17+ | 解压后双击 `run.bat`；配置文件在 `resources/` 下，可直接改，切 MySQL 不用重编译 |
| `图书管理系统-v1.1.0-免JDK版.zip` | 无，自带 Java 运行时 | `jpackage` 生成，双击 `LibrarySystem.exe` 运行；配置已打进 jar，改配置需重新打包 |

请参阅开头的双端同步说明。

## 切换到 MySQL

系统默认走 H2，业务代码完全按 JDBC 标准接口编写，切库不需要改一行 Java 代码。

**第 1 步（仅空库）** 建表脚本会删除同名表。已有旧版项目库请先备份，只执行所需增量脚本：先执行一次 `sql/upgrade-catalog-mysql.sql` 添加图书字段并补充示例简介，再执行 `sql/upgrade-message-mysql.sql` 创建消息表，然后继续第 2 步。切勿在原库上重新初始化。

```bash
mysql -u root -p < sql/schema-mysql.sql
mysql -u root -p < sql/init-mysql.sql
mysql -u root -p < sql/demo-data-mysql.sql   # 可选：生成借阅与逾期记录，便于演示
```

前两个脚本创建 `library_db` 库、五张表与 13 本图书、6 个账号。第三个脚本是**可选的演示数据**：4 条借阅记录（1 条逾期、2 条在借、1 条已还），执行后工作台、逾期清单、借阅排行才有内容可看。

三个脚本内部都写了 `SET NAMES utf8mb4`。中文 Windows 下 mysql 客户端默认字符集不是 utf8mb4，漏掉这行会报 `Data too long for column 'name'`——不是表结构问题，是编码问题。

**第 2 步** 将源码版的 src/main/resources/db.properties 或部署版的 resources/db.properties 替换为以下内容，填写自己的数据库账号和密码。提交项目时恢复默认配置。

    jdbc.driver=com.mysql.cj.jdbc.Driver
    jdbc.url=jdbc:mysql://localhost:3306/library_db?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai
    jdbc.username=your_user
    jdbc.password=your_password

## 演示账号

内置演示账号的初始密码均为 `123456`。

| 账号 | 角色 | 说明 |
|------|------|------|
| `admin` | 管理员 | 全部功能，含图书增删改、读者管理、统计报表 |
| `R001` | 读者 | 可借 5 本、借期 30 天 |
| `R007` / `R014` / `R021` / `R033` | 读者 | R033 初始停用，其余可登录 |

初始图书 13 种。**借阅记录默认不带**——执行 `sql/demo-data-mysql.sql` 后会生成 4 条：1 条逾期、2 条在借、1 条已归还，工作台与统计页随即有数据可看。

## 测试

在命令行运行 **test.cmd**。每次新建 H2 内存库，不读写工作数据库。失败时返回非零退出码。

| 场景 | 操作 | 预期结果 |
|---|---|---|
| 登录 | 使用管理员演示账号 | 返回管理员角色 |
| 检索 | 输入 java* | 通配符转换为 java% |
| 借阅 | 借一本有库存的图书 | 可借数减一 |
| 自助借书 | 读者以本人身份借一本有库存的图书 | 借阅成功，库存减一，生成借阅消息 |
| 重复借阅 | 未还书时再次借同一本 | 拒绝操作 |
| 归还 | 归还逾期 10 天的图书 | 罚金 2.00 元 |
| 逾期提醒 | 扫描已逾期的借阅并重复扫描 | 只生成一条提醒，未读数不重复增加 |
| 消息已读 | 标记一条、再全部标记已读 | 未读数递减直到清零 |
| 删除 | 删除已有借阅历史的图书 | 阻止删除 |

覆盖范围：登录鉴权、角色多态、通配符转换（含 `%` `_` 转义）、借还事务、重复借阅、借阅上限、逾期判定、罚金封顶、自助借书、消息生成与去重、消息归属校验、已读状态、图书与读者 CRUD、删除保护、统计查询。

`test/UiShot.java` 用于把十个界面离屏渲染成 PNG（开发自检用，不影响运行）：

```bash
javac -encoding UTF-8 -d build -cp "build;lib/h2.jar" test/UiShot.java
java -Dfile.encoding=UTF-8 -cp "build;src/main/resources;lib/h2.jar" com.hznu.library.UiShot shots
```

## 常见问题

**启动提示「数据库初始化失败」**

确认 `lib/` 下驱动 jar 存在，且 `db.properties` 里的 URL、账号密码与当前数据库匹配。切到 MySQL 时若忘了执行 `sql/` 下的脚本，会提示表不存在。

**想重置演示数据**

关掉程序，先备份并重命名实际使用的共享数据文件夹（会同时影响所有新版客户端），重新启动。H2 会重新建表并灌入初始数据。

**界面字体在 4K 屏上偏小**

启动时加缩放参数：

```bash
java -Dsun.java2d.uiScale=1.5 -cp "..." com.hznu.library.Main
```

**没有图形环境（服务器 / 远程终端）**

用控制台界面：`run.cmd --console` 或命令行加 `--console`。

**中文显示成乱码**

Windows 终端需先执行 `chcp 65001`（`run.cmd` 已内置），运行命令保留 `-Dfile.encoding=UTF-8`。

## 设计文档

详细的架构、类结构、数据库设计、流程与界面规范见同目录上级的《图书管理系统总体框架设计.docx》。核心设计约定：

- 事务开在 Service 层，`DBUtil` 用 `ThreadLocal` 把连接绑定到当前线程，DAO 取到的是同一个连接
- 库存扣减用 `UPDATE ... WHERE available_count > 0` 条件更新，不写「先查再改」
- 通配符转换 `LikePattern.toLike()` 是不碰数据库的纯函数，先转义 `\ % _`、再替换 `* ?`
- 界面层只做三件事：取值、调 Service、渲染；耗时查询走 `SwingWorker`

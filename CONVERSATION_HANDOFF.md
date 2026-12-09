# TimeADB 对话交接记录

本文是本次对话的需求与实现摘要，供下一次对话接续开发使用，不是逐字聊天记录。使用前应核对当前源码、Git 状态及项目说明，源码可能已继续更新。

会话基准日期：2026-12-08，时区 America/Los_Angeles。

## 1. 下次对话如何接续

可以向助手发送：

> 请先阅读项目根目录的 CONVERSATION_HANDOFF.md 和 README.md，检查当前代码与 Git 状态，然后继续完成我接下来提出的任务。不要重复实现已经完成的功能。

目前最后完成的是 Java 源码的包结构整理。用户本轮只要求保存交接文档，没有要求立即开发倒计时功能或其他新功能。

## 2. 用户偏好与工作约定

- 默认使用中文，沟通简洁，直接执行已经授权的工作。
- 修改前先检查项目结构，遵循现有命名，避免修改无关文件。
- 用户要求“分类”“用文件夹包装”时，重点是整理文件和 Java 包，不要擅自扩大为业务重写。
- 公用能力应能被定时与倒计时共同使用，不要全部塞进定时功能包。
- 未经明确要求，不提交 Git、不创建分支、不启用子代理。
- 破坏性操作需要先解释影响；不要覆盖用户自己的改动。
- 本次检查未发现仓库内的 AGENTS.md 文件；后续仍需检查是否有新增指令。

用户提供的个人环境偏好是 Arch Linux、Bash、Niri nctalia、pacman，优先 Linux 原生方案。本次工作区显示为 `/data/project/TimeADB`，环境描述曾写 PowerShell，但实际命令工具执行的是 Bash。下次应以实际运行环境为准。

## 3. 项目概况

- 名称：TimeADB。
- 目标：定时与倒计时执行设备命令的 Android 应用。
- 语言与 UI：Java、XML 布局、Fragment、Material Components。
- namespace 与 applicationId：`com.ymlku`。
- Java：11。
- minSdk：26；compileSdk 与 targetSdk：37。
- AGP：9.5.3；Gradle Wrapper：9.6.0。
- AppCompat：1.6.1；Material Components：1.10.0。
- Shizuku API 与 Provider：13.1.5。
- 版本目录：`gradle/libs.versions.toml`。
- 模块构建配置：`app/build.gradle.kts`，已启用 AIDL。

以上为本次读取的项目配置，不代表外部依赖的最新版本。

## 4. 需求与开发经过

1. 用户最初要求添加显示 hello world 的空白页，随后要求删除；该临时页面已删除。
2. 建立主界面和底部导航，三个入口为“定时、倒计时、设置”。
3. 定时页使用一行两张圆角卡片展示任务，显示标题、副标题、执行日期和时间，右下角放添加按钮，初始使用虚拟任务。
4. 添加任务表单，包含标题、可选副标题、可选备注、执行日期和时间、执行命令。
5. 按单行命令前缀显示 ROOT SHELL、ADB 或自定义命令类型。
6. 点击任务卡片打开修改表单，保存后更新原任务并返回定时页。
7. 实现定时执行 ADB 命令。用户明确选择：**通过本机 Shizuku 执行 shell 命令**。
8. 补齐权限设置、后台执行、执行记录、状态展示及调度测试。
9. 用户指出 Shizuku 依赖的 IDE 引用错误；命令行构建成功，当时判断可能需要 Android Studio 重新同步 Gradle，未修改依赖声明。
10. 多次调整文件归类，最终采用下述目录结构，保留类名和业务逻辑。

## 5. 当前 Java 包结构

源码根目录：`app/src/main/java/com/ymlku/`。

```text
com/ymlku/
├── ui/
│   ├── main/
│   │   └── MainActivity.java
│   ├── timer/
│   │   ├── TimerFragment.java
│   │   └── AddTimerTaskDialog.java
│   ├── countdown/
│   │   └── CountdownFragment.java
│   └── settings/
│       └── SettingsFragment.java
├── data/
│   ├── model/
│   │   └── TimerTask.java
│   └── local/
│       ├── TimerTaskStore.java
│       └── TaskExecutionStore.java
├── scheduler/
│   └── TimerTaskScheduler.java
├── receiver/
│   ├── TimerAlarmReceiver.java
│   └── TimerRestoreReceiver.java
├── service/
│   ├── TimerExecutionService.java
│   └── TimerShellService.java
└── shell/
    ├── AdbShellCommand.java
    ├── ShizukuShellClient.java
    └── TimerCommandType.java
```

- 共用命令能力放在 `shell/`，共用执行记录存储放在 `data/local/`。
- 旧的顶层类位置，以及中间方案中的顶层 `timer/`、`common/` 包，已不再使用。
- Manifest 入口为 `.ui.main.MainActivity`，接收器在 `.receiver`，前台服务在 `.service`。
- AIDL 仍位于 `app/src/main/aidl/com/ymlku/ITimerShellService.aidl`，接口包名保留 `com.ymlku`；没有随 Java 文件移动。
- Shizuku 客户端使用 `TimerShellService.class.getName()` 获取用户服务类名。
- 分包时仅开放跨包调用所需成员，没有新增 Repository、ViewModel 或领域层。

## 6. 已实现的交互与数据

### 页面与表单

- 主界面支持底部导航切换，并恢复选中的导航项。
- 定时页为双列卡片，支持添加、修改任务，显示执行状态。
- 保留 6 个示例任务，ID 为 `demo_0` 至 `demo_5`。
- 示例任务包括修改后的示例卡片，均不会自动执行。
- 表单必填项为标题、日期、时间、命令；副标题与备注可空。
- 校验未来执行时间；编辑既有任务时允许保持原来的过去时间。
- 表单支持重建后的草稿恢复；按稳定任务 ID 修改，不依赖标题区分任务。
- 点击卡片可查看执行状态、输出及退出码。
- 设置页提供 Shizuku 授权、精确定时权限入口及可选通知权限入口。
- 倒计时页面仍是占位页面，尚未实现倒计时任务表单、持久化或触发执行。

### 命令识别与实际支持范围

- `TimerCommandType`：单行且前缀 token 为小写 `adb` 时显示 ADB，为 `su` 时显示 ROOT SHELL；多行或前缀不匹配时显示自定义命令。
- 命令类型标签与能否执行是两回事：当前只自动执行**单行 `adb shell <命令>`**。
- 不支持电脑端 `adb install`、`push`、`devices`、设备选择参数、ROOT SHELL 或多行命令执行；这些任务仍可保存，并显示暂不支持执行。
- `AdbShellCommand` 去除 `adb shell` 前缀，保留内部 shell 运算符和参数引号，对符合条件的整段单层引号进行处理。
- 拒绝空命令、空字符及不支持的参数形式。

### 持久化

- `TimerTask` 包含 ID、标题、副标题、备注、`LocalDateTime` 执行时间、命令，支持 Bundle 与 JSON 序列化。
- `TimerTaskStore` 使用 SharedPreferences：文件名 `timer_tasks`，键 `tasks`，值为 JSON 数组。
- 兼容旧数据缺少 ID 的迁移，生成并保存稳定 ID。
- `TaskExecutionStore` 使用 SharedPreferences：文件名 `timer_execution`，按任务 ID 保存 revision、状态、输出、更新时间及进程会话标记。
- 执行 revision 为 `executionTime + "\n" + command`，因此只改标题、备注不会重新执行；改时间或命令可重新调度。
- 包结构调整没有改变这些存储键和格式。

## 7. 定时执行链路与约束

```text
添加或修改任务
  → TimerTaskStore 保存
  → TimerTaskScheduler 设置精确闹钟
  → TimerAlarmReceiver 校验任务 ID、revision、时间和状态
  → TimerExecutionService 启动前台执行
  → TaskExecutionStore.claim 抢占一次执行资格
  → ShizukuShellClient 绑定用户服务
  → TimerShellService 执行 /system/bin/sh -c
  → 保存退出码、输出与执行状态
  → 定时卡片刷新
```

- 调度使用 `AlarmManager.setExactAndAllowWhileIdle`，按设备当前时区转换本地日期和时间。
- Android 12 及以上检查精确定时权限；缺少权限显示等待授权，不伪装为已调度。
- 前台执行服务使用通知，较新系统使用 shortService 类型。
- Shizuku 使用 UserService API 和 AIDL，不使用已弃用的 newProcess 方案。
- 每次执行创建独立用户服务会话，结束后解绑移除。
- shell 执行等待上限为 30 秒，输出保留约 32 KiB，超限截断；输出合并标准输出与标准错误。
- 超时终止启动的 shell；自行派生的后台子进程不保证一并终止。
- 缺少 Shizuku 连接或授权时记录失败，不自动重试。
- 已完成、失败、错过的任务不自动补执行；更改命令或执行时间可以重新调度。
- 系统启动、应用更新、时间或时区变化、精确定时授权变化时尝试恢复调度；应用恢复前台时也进行恢复检查。
- 重启后恢复未来任务；执行时间已过的任务不补执行。重启后 Shizuku 需要重新启动。
- 应用被强行停止后需要重新打开；系统待机、闹钟频率限制及厂商后台策略可能影响触发时间。

### 已处理的并发问题

- 任务存储、执行状态及调度共享 `TimerTaskStore.LOCK`，避免修改与后台处理竞态。
- 写入等待执行状态后再安装闹钟，避免刚安装就触发却读不到状态。
- 普通返回应用时，不取消已到期但尚未被服务领取的等待闹钟。
- PendingIntent 身份包含任务 ID 和 revision，编辑后取消旧版本闹钟。
- 抢占执行资格只允许 WAITING → RUNNING，避免重复投递导致重复执行。
- 完成写入校验当前任务 revision，旧命令的执行结果不能覆盖修改后的任务。
- 记录进程会话，识别跨进程中断的 RUNNING 状态并标记失败、结果未知，不自动重试。

## 8. 共用能力的后续扩展注意点

用户明确指出 `AdbShellCommand`、`ShizukuShellClient`、`TaskExecutionStore` 不是定时功能独占，倒计时也会使用它们。

当前已经按职责分包，但尚未完成通用任务抽象：

- `AdbShellCommand.supports` 仍接受 `TimerTask`，并包含示例 ID 判断。
- `TaskExecutionStore` 仍接受 `TimerTask`，通过 `TimerTaskStore` 判断任务是否为当前版本，使用原有存储文件名。
- `ShizukuShellClient` 仍绑定名为 `TimerShellService` 的用户服务。

因此，下次真正实现倒计时复用时，需要按实际需求处理任务模型、任务来源校验及记录 ID 的隔离，不能只复制调用并声称已完全通用。此次只整理目录，没有提前开发这部分功能。

## 9. 测试与验证记录

最终分包后执行过：

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:lintDebug --offline --no-configuration-cache
./gradlew :app:connectedDebugAndroidTest --offline --no-configuration-cache
```

- 应用与设备测试 APK 构建成功。
- 7 项 JVM 单元测试通过，覆盖命令分类、ADB shell 提取和拒绝不支持的输入等。
- 设备回归共 16 项，覆盖页面导航、表单、编辑、迁移、调度状态、重复执行保护、旧结果隔离、输出及真实闹钟触发。
- 最后一次整套设备测试中，15 项通过，1 项因缺少精确定时权限跳过；随后为模拟器安装测试构建、补授权并单独运行该项，通过 `OK (1 test)`。
- 因此“16 项设备测试通过”是整套回归与补测的合计，不是同一次测试报告全部通过。
- `lintDebug` 成功，最后记录为 0 errors、10 warnings，未为此次整理修改无关警告。
- `git diff --check` 通过。

当前测试位置：

```text
app/src/test/java/com/ymlku/shell/AdbShellCommandTest.java
app/src/test/java/com/ymlku/shell/TimerCommandTypeTest.java
app/src/test/java/com/ymlku/ExampleUnitTest.java
app/src/androidTest/java/com/ymlku/ui/main/MainNavigationTest.java
app/src/androidTest/java/com/ymlku/ui/timer/AddTimerTaskTest.java
app/src/androidTest/java/com/ymlku/scheduler/TimerExecutionTest.java
app/src/androidTest/java/com/ymlku/ExampleInstrumentedTest.java
```

真实闹钟集成测试为 `TimerExecutionTest#alarmTriggersForegroundServiceAndRecordsShizukuResult`：需要精确定时权限；Shizuku 已授权时断言执行成功，未授权时断言记录 Shizuku 失败原因。测试通过不一定代表该次运行已经完成特权命令成功路径，应结合授权状态与日志判断。

本次较早阶段曾通过日志确认 Shizuku 用户服务启动并执行测试命令。最后分包后补测通过，但不应把模拟器结果表述为所有真实设备、锁屏待机或重启场景均已实测。

### 工具环境说明

- 本次使用的测试设备为 `emulator-5554`，设备测试报告显示 Android 17。
- 设备和测试报告中的时间可能与用户时区显示不同，不要把设备时间直接当作会话日期。
- Gradle 用户缓存、ADB 服务及网络访问在本次沙箱中可能需要提权许可；不要静默绕过权限限制。
- 项目使用较旧的 Espresso，之前与 API 37 的部分操作存在兼容性问题；现有 UI 测试主要使用 ActivityScenario、主线程 performClick 和 waitForIdleSync。
- `--offline` 仅在依赖已缓存时可用；不要假定新环境也有缓存。

## 10. 曾出现的 IDE 报错

用户曾报告 `app/build.gradle.kts` 第 41、42 行：

```text
Unresolved reference 'shizuku' on receiver of type 'LibrariesForLibs'.
```

当时依赖为：

```kotlin
implementation(libs.shizuku.api)
implementation(libs.shizuku.provider)
```

`gradle/libs.versions.toml` 已定义 `shizuku-api`、`shizuku-provider`，命令行 `:app:assembleDebug` 验证通过。建议 Android Studio 执行 Sync Project with Gradle Files；没有通过硬编码 Maven 坐标替换版本目录。下一次若仍出现，先区分 IDE 索引问题与实际 Gradle 构建失败，再处理。

## 11. 后续工作边界

- 等待用户提出下一步具体需求，不主动把本文中的候选事项当成已授权任务。
- 倒计时业务尚未实现，是潜在后续方向。
- ROOT SHELL、电脑端 ADB、多行自定义命令均未实现自动执行。
- 不要把本次包结构描述为 Android 官方强制的目录模板；这是按当前项目职责划分的组织方式。
- 改动后按范围运行必要验证；单纯更新这份文档不需要重新跑 Android 全量测试。

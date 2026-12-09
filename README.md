# TimeADB
支持定时和倒计时执行adb指令的软件（开发中）

## 代码目录

`app/src/main/java/com/ymlku/` 下按用途整理：

```text
com/ymlku/
├── ui/
│   ├── main/         MainActivity，应用入口与底部导航
│   ├── timer/        定时页面与任务表单
│   ├── countdown/    倒计时页面
│   └── settings/     设置页面
├── data/
│   ├── model/        任务数据模型
│   └── local/        任务与执行记录的本地存储
├── scheduler/        定时调度与恢复
├── receiver/         闹钟及系统事件广播接收器
├── service/          后台执行服务与 Shizuku 用户服务
└── shell/            共用命令解析、命令类型与 Shizuku 客户端
```

定时与倒计时共用的命令能力放在 `shell/`，执行记录放在 `data/local/`。单元测试及设备测试按对应源码包组织。此次调整保留现有类名、业务逻辑和存储格式。

## 定时 ADB 命令

1. 安装并启动 Shizuku，在 TimeADB 的「设置」页授予 Shizuku 权限。
2. 在「设置」页允许「闹钟和提醒」；执行通知权限可选。
3. 添加未来日期和时间的任务，例如 `adb shell echo hello`。
4. 到时自动执行一次，卡片显示执行状态；点击卡片可查看输出、退出码并修改任务。

命令通过 Shizuku 在本机执行，支持单行 `adb shell <命令>`，保留 shell 运算符和参数引号。单层包裹整个命令的引号可以省略。不支持电脑端 `adb install`、`push`、设备选择参数、ROOT SHELL 或多行命令；这些任务仍可保存，卡片会标明暂不支持执行。示例卡片始终不自动执行。

修改命令或执行时间会重新调度；只修改标题、备注不会重复执行。已完成、失败或错过的任务不会自动重试。设备重启后恢复未来任务，需要重新启动 Shizuku；强行停止应用后需重新打开。执行中断时会记录结果未知，避免重复执行。

每次执行最多等待 30 秒并保留约 32 KiB 输出，超时终止启动的 shell；命令自行派生的后台进程不保证随之终止。系统省电策略、待机时的精确闹钟频率限制及厂商后台限制可能影响触发时间。

## 验证

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

设备测试涵盖表单、编辑、调度恢复、重复触发保护、修改后的旧结果隔离、命令输出及真实闹钟触发。闹钟集成测试需先允许精确定时权限；Shizuku 已授权时校验执行成功，未授权时校验失败状态及原因。

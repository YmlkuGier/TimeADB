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
└── shell/            共用命令解析、进程执行及 Shizuku、Root 客户端
```

定时与倒计时共用的命令能力放在 `shell/`，执行记录放在 `data/local/`。单元测试及设备测试按对应源码包组织。

## 定时 ADB 命令

1. 安装并启动 Shizuku，在 TimeADB 的「设置」页授予 Shizuku 权限。
2. 在「设置」页允许「闹钟和提醒」；执行通知权限可选。
3. 添加未来日期和时间的任务，例如 `adb shell echo hello`。
4. 到时自动执行一次，卡片显示执行状态；点击卡片可查看输出、退出码并修改任务。

单条 `adb shell <命令>` 通过 Shizuku 在设备 Shell 中执行，保留 shell 运算符和参数引号；命令前后的空行会忽略。电脑端 `adb install`、`push`、`devices` 和设备选择参数仍不支持。

## 定时 ROOT SHELL 命令

1. 设备需要已 Root 并提供 `su`。在 TimeADB「设置」页点击「授权并检测 Root」，在 Root 管理器中持续允许 TimeADB。
2. 允许「闹钟和提醒」，添加未来时间的任务，例如 `su -c id` 或 `su -c 'echo hello && id'`。
3. 到时应用直接调用 `su -c`，检查执行身份为 UID 0 后运行命令；无需启动或授权 Shizuku。卡片可查看状态、退出码及合并后的标准输出和错误输出。

支持单行 `su -c <命令>`，`-c` 后的完整内容作为 Root shell 脚本执行，包含管道、重定向及参数引号。交互式 `su`、`su 0` 和其他 `su` 参数不支持自动执行。

## 定时自定义命令

自定义命令通过 Shizuku 执行完整的设备 Shell 脚本，不局限于 ADB。可以使用普通命令、变量、循环、条件、管道、重定向和多条命令，例如：

```sh
name="TimeADB"
echo "开始：$name"
adb shell settings put system screen_brightness 80
if adb shell test -f /sdcard/ready; then
  echo "设备已准备好"
fi
```

脚本中的 `adb` 仅支持 `adb shell <命令>`，会直接在设备 Shell 中执行；不支持电脑端 `adb install`、`push`、`devices` 或设备选择参数。自定义脚本需要 Shizuku 已启动并授权。

未安装 `su`、拒绝授权、授权过期或超时会记录失败，不会转用 Shizuku 或自动重试。请预先完成 Root 授权，后台执行时可能无法及时处理授权弹窗。设置页显示的是上次检测结果，实际执行仍会检查权限。

修改命令或执行时间会重新调度；只修改标题、备注不会重复执行。已完成、失败或错过的任务不会自动重试。设备重启后恢复未来任务，ADB 任务需要重新启动 Shizuku；强行停止应用后需重新打开。执行中断时会记录结果未知，避免重复执行。

每次执行最多等待 30 秒（Root 执行包含等待授权）并保留约 32 KiB 输出，超时终止启动的 shell 或 su 进程；命令自行派生的后台进程不保证随之终止。系统省电策略、待机时的精确闹钟频率限制及厂商后台限制可能影响触发时间。

## 倒计时

倒计时任务支持添加、修改、长按删除，以及开始、暂停和重置。开始后按实际经过时间更新剩余时长，暂停保留进度，重置恢复设定时长并暂停；归零后点击开始可重新计时。各任务独立运行，倒计时结束暂不执行命令。

切换页面、进入后台或重开应用后会恢复进度，无需后台常驻服务。修改时长会重置并暂停，只修改标题、副标题、备注或命令会保留进度。设备重启后，正在运行的任务恢复为完整时长并暂停，已暂停的任务保留剩余时间。

## 验证

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

设备测试涵盖表单、编辑、调度恢复、重复触发保护、修改后的旧结果隔离、命令输出、超时、Root 授权入口及真实闹钟触发。闹钟集成测试需先允许精确定时权限；ADB 测试在 Shizuku 已授权时校验执行成功，未授权时校验失败状态及原因。Root 测试在设备允许应用获得 Root 时校验 UID 0 和命令输出，否则校验失败原因；失败路径通过不代表已经实测 Root 命令执行成功。

## 后续计划
- [ ] 倒计时执行adb功能
- [ ] 周期定时执行adb功能

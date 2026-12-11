package com.ymlku.shell;

import android.os.Bundle;

public final class RootShellClient {
    public Bundle execute(String command) {
        String shell = RootShellCommand.extract(command);
        Bundle result = ShellCommandExecutor.execute("su", "-c",
                "if [ \"$(/system/bin/id -u)\" != 0 ]; then "
                        + "echo '未获得 Root 权限，请在 Root 管理器中允许 TimeADB' >&2; "
                        + "exit 126; fi\n" + shell);
        if (result.getInt("exit_code", -1) != 0) {
            result.putString("output", "ROOT SHELL 执行失败，请检查命令输出及 TimeADB 的 Root 授权。"
                    + "设备需要提供 su。\n" + result.getString("output", ""));
        }
        return result;
    }
}

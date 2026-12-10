package com.ymlku.service;

import com.ymlku.ITimerShellService;
import com.ymlku.shell.AdbShellCommand;
import com.ymlku.shell.CustomShellCommand;
import com.ymlku.shell.ShellCommandExecutor;
import com.ymlku.shell.TimerCommandType;

import android.os.Bundle;

import androidx.annotation.Keep;

@Keep
public class TimerShellService extends ITimerShellService.Stub {
    @Keep
    public TimerShellService() {
    }

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public Bundle execute(String command) {
        try {
            if (TimerCommandType.fromCommand(command) == TimerCommandType.ROOT_SHELL) {
                throw new IllegalArgumentException("ROOT SHELL 命令需由应用直接请求 Root 执行");
            }
            String script = TimerCommandType.fromCommand(command) == TimerCommandType.ADB
                    ? AdbShellCommand.extract(command)
                    : CustomShellCommand.script(command);
            return ShellCommandExecutor.execute("/system/bin/sh", "-c", script);
        } catch (Exception exception) {
            Bundle result = new Bundle();
            result.putInt("exit_code", -1);
            result.putString("output", exception.toString());
            return result;
        }
    }
}

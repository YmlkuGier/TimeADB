package com.ymlku.service;

import com.ymlku.ITimerShellService;
import com.ymlku.shell.AdbShellCommand;
import com.ymlku.shell.ShellCommandExecutor;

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
            return ShellCommandExecutor.execute("/system/bin/sh", "-c", AdbShellCommand.extract(command));
        } catch (Exception exception) {
            Bundle result = new Bundle();
            result.putInt("exit_code", -1);
            result.putString("output", exception.toString());
            return result;
        }
    }
}

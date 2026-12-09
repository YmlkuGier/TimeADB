package com.ymlku.shell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ShellCommandExecutorTest {
    @Test
    public void closesStandardInputAndReportsMissingExecutable() {
        Bundle closedInput = ShellCommandExecutor.execute("/system/bin/sh", "-c", "cat; echo done");
        assertEquals(0, closedInput.getInt("exit_code"));
        assertEquals("done\n", closedInput.getString("output"));
        Bundle missing = ShellCommandExecutor.execute("/nonexistent/timeadb-su", "-c", "id");
        assertEquals(-1, missing.getInt("exit_code"));
        assertTrue(missing.getString("output").contains("IOException"));
    }

    @Test
    public void terminatesCommandsThatExceedTimeout() {
        long started = SystemClock.elapsedRealtime();
        Bundle timeout = ShellCommandExecutor.execute(1, "/system/bin/sh", "-c", "exec sleep 60");
        assertEquals(-1, timeout.getInt("exit_code"));
        assertTrue(timeout.getString("output").contains("已终止"));
        assertTrue(SystemClock.elapsedRealtime() - started < 5000);
    }

    @Test
    public void rootClientChecksIdentityOrExplainsFailure() {
        Bundle result = new RootShellClient().execute("su -c id -u");
        Log.i("TimeADBTest", "Root 检测退出码：" + result.getInt("exit_code", -1)
                + "，输出：" + result.getString("output", ""));
        if (result.getInt("exit_code", -1) == 0) {
            assertEquals("0", result.getString("output", "").trim());
        } else {
            assertTrue(result.getString("output", "").contains("ROOT SHELL"));
            assertTrue(result.getString("output", "").contains("Root 授权"));
        }
    }
}

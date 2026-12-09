package com.ymlku.shell;

import com.ymlku.data.model.TimerTask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDateTime;

public class AdbShellCommandTest {
    @Test
    public void extractsShellAndPreservesOperatorsAndInnerQuotes() {
        assertEquals("echo 'hello world' && id",
                AdbShellCommand.extract("  adb\tshell\techo 'hello world' && id  "));
        assertEquals("echo hello && id", AdbShellCommand.extract("adb shell \"echo hello && id\""));
        assertEquals("echo hello", AdbShellCommand.extract("adb shell 'echo hello'"));
        assertEquals("printf \"%s\" \"hello world\"",
                AdbShellCommand.extract("adb shell printf \"%s\" \"hello world\""));
    }

    @Test
    public void rejectsUnsupportedCommands() {
        String[] commands = {null, "", "adb", "adb shell", "adb shell   ",
                "adb devices", "adb install app.apk", "adb push a b", "adb -s device shell id",
                "adb shell -T id", "ADB shell id", "su -c id", "echo hello",
                "adb shell id\nadb shell pwd", "adb shell id\r", "adb shell id\u2028pwd",
                "adb shell echo \0", "adb shell ''", "adb shell \" \""};
        for (String command : commands) {
            assertThrows(String.valueOf(command), IllegalArgumentException.class,
                    () -> AdbShellCommand.extract(command));
        }
    }

    @Test
    public void examplesNeverExecuteEvenAfterEditing() {
        LocalDateTime time = LocalDateTime.now().plusDays(1);
        assertFalse(AdbShellCommand.supports(
                new TimerTask("demo_0", "示例", "", "", time, "adb shell id")));
        assertTrue(AdbShellCommand.supports(new TimerTask("任务", "", "", time, "adb shell id")));
    }
}

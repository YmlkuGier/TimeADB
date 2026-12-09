package com.ymlku.shell;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TimerCommandTypeTest {
    @Test
    public void identifiesSingleLineAdbCommands() {
        assertEquals(TimerCommandType.ADB,
                TimerCommandType.fromCommand("adb shell settings get system screen_brightness"));
        assertEquals(TimerCommandType.ADB, TimerCommandType.fromCommand("  adb install app.apk  "));
        assertEquals(TimerCommandType.ADB, TimerCommandType.fromCommand("adb\tdevices"));
        assertEquals(TimerCommandType.ADB, TimerCommandType.fromCommand("adb"));
    }

    @Test
    public void identifiesSingleLineRootShellCommands() {
        assertEquals(TimerCommandType.ROOT_SHELL, TimerCommandType.fromCommand("su -c id"));
        assertEquals(TimerCommandType.ROOT_SHELL,
                TimerCommandType.fromCommand("su --command reboot"));
        assertEquals(TimerCommandType.ROOT_SHELL, TimerCommandType.fromCommand("  su 0 id  "));
        assertEquals(TimerCommandType.ROOT_SHELL, TimerCommandType.fromCommand("su"));
    }

    @Test
    public void usesCustomTypeForMultilineOrUnknownCommands() {
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("adb shell id\nadb shell pwd"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("su -c id\necho hello"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("adb shell id\r\n"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("\nadb devices"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("su -c id\rpwd"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("adb devices\u2028pwd"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("shell id"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("echo hello"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("adbfoo shell id"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("sudo id"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("ADB devices"));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand("   "));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand(""));
        assertEquals(TimerCommandType.CUSTOM, TimerCommandType.fromCommand(null));
    }
}

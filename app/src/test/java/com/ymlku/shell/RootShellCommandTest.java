package com.ymlku.shell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RootShellCommandTest {
    @Test
    public void extractsScriptAndPreservesOperatorsAndParameterQuotes() {
        assertEquals("id", RootShellCommand.extract("  su\t-c\tid  "));
        assertEquals("id", RootShellCommand.extract("\r\n \t\nsu -c id\n\n"));
        assertEquals("id", RootShellCommand.extract("su -c id\r"));
        assertEquals("echo 'hello world' && id | cat > /dev/null",
                RootShellCommand.extract("su -c echo 'hello world' && id | cat > /dev/null"));
        assertEquals("printf \"%s\" \"hello world\"",
                RootShellCommand.extract("su -c printf \"%s\" \"hello world\""));
    }

    @Test
    public void unwrapsOneShellArgumentAndKeepsNestedQuotes() {
        assertEquals("echo hello && id", RootShellCommand.extract("su -c 'echo hello && id'"));
        assertEquals("echo 'hello world'", RootShellCommand.extract("su -c \"echo 'hello world'\""));
        assertEquals("printf \"%s\" \"hello world\"",
                RootShellCommand.extract("su -c \"printf \\\"%s\\\" \\\"hello world\\\"\""));
        assertEquals("echo 'hello'", RootShellCommand.extract("su -c 'echo '\\''hello'\\'''"));
        assertEquals("printf '%s\\n' \"$HOME\"",
                RootShellCommand.extract("su -c \"printf '%s\\n' \\\"\\$HOME\\\"\""));
    }

    @Test
    public void rejectsInteractiveUnsupportedEmptyAndMultilineCommands() {
        String[] commands = {null, "", "su", "su -c", "su -c   ", "su 0 id",
                "su --command id", "su -c -h", "SU -c id", "adb shell id", "id",
                "su -c ''", "su -c \" \"", "su -c id\npwd",
                "su -c id\u2028pwd", "su -c echo \0", "su -c 'echo hello",
                "su -c \"echo hello", "su -c 'id' && id", "su -c 'id' extra", "su -c 'id'\\"};
        for (String command : commands) {
            assertThrows(String.valueOf(command), IllegalArgumentException.class,
                    () -> RootShellCommand.extract(command));
        }
    }

    @Test
    public void executableCommandsIncludeAdbRootAndCustomScripts() {
        assertTrue(TimerCommandType.supportsExecution("adb shell id"));
        assertTrue(TimerCommandType.supportsExecution("su -c id"));
        assertTrue(TimerCommandType.supportsExecution("su -c 'echo hello && id'"));
        assertFalse(TimerCommandType.supportsExecution("adb devices"));
        assertFalse(TimerCommandType.supportsExecution("su"));
        assertFalse(TimerCommandType.supportsExecution("su 0 id"));
        assertFalse(TimerCommandType.supportsExecution("su -c ''"));
        assertTrue(TimerCommandType.supportsExecution("su -c id\npwd"));
        assertTrue(TimerCommandType.supportsExecution("echo hello"));
    }
}

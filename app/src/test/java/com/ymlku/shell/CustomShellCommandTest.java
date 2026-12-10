package com.ymlku.shell;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CustomShellCommandTest {
    @Test
    public void supportsOrdinaryShellAndMixedMultilineScripts() {
        String[] commands = {"echo hello", "id", "settings get system screen_brightness",
                "name=hello\nprintf '%s' \"$name\"",
                "adb shell id\nadb shell pwd",
                "for value in one two; do\n  echo \"$value\"\ndone",
                "if true; then\n  adb shell echo hello\nfi"};
        for (String command : commands) {
            assertTrue(command, TimerCommandType.supportsExecution(command));
        }
    }

    @Test
    public void rejectsEmptyAndNullContainingScripts() {
        for (String command : new String[]{null, "", " \t\r\n \n", "echo \0hello"}) {
            assertFalse(TimerCommandType.supportsExecution(command));
            assertThrows(IllegalArgumentException.class, () -> CustomShellCommand.script(command));
        }
    }

    @Test
    public void preservesScriptWhitespaceQuotesHeredocsAndUnicodeText() {
        String script = "\n  value='hello world'\ncat <<'EOF'\nadb shell literal\n\nEOF\n"
                + "printf '%s' 'text\u2028content'\n\n";
        assertTrue(CustomShellCommand.script(script).endsWith(script));
    }

    @Test
    public void acceptsPastedWindowsLineEndings() {
        assertTrue(CustomShellCommand.script("echo one\r\necho two\r")
                .endsWith("echo one\necho two\n"));
    }
}

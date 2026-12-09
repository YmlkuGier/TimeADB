package com.ymlku.shell;

import com.ymlku.data.model.TimerTask;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AdbShellCommand {
    private static final Pattern COMMAND = Pattern.compile("^adb[ \\t]+shell[ \\t]+(.+)$");

    public static String extract(String command) {
        if (TimerCommandType.fromCommand(command) != TimerCommandType.ADB) {
            throw new IllegalArgumentException("仅支持单行 adb shell <命令>");
        }
        if (command.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("命令不能包含空字符");
        }
        Matcher matcher = COMMAND.matcher(command.trim());
        if (!matcher.matches() || matcher.group(1).trim().isEmpty()
                || matcher.group(1).trim().startsWith("-")) {
            throw new IllegalArgumentException("仅支持 adb shell <命令>，不支持电脑端命令或设备选择参数");
        }
        String shell = matcher.group(1).trim();
        if (shell.length() >= 2 && ((shell.startsWith("\"") && shell.endsWith("\""))
                || (shell.startsWith("'") && shell.endsWith("'")))) {
            char quote = shell.charAt(0);
            String content = shell.substring(1, shell.length() - 1);
            if (content.indexOf(quote) < 0) {
                if (content.trim().isEmpty()) {
                    throw new IllegalArgumentException("执行的命令不能为空");
                }
                return content;
            }
        }
        return shell;
    }

    public static boolean supports(TimerTask task) {
        try {
            extract(task.command);
            return !task.id.startsWith("demo_");
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}

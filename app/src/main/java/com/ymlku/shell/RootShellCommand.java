package com.ymlku.shell;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RootShellCommand {
    private static final Pattern COMMAND = Pattern.compile("^su[ \\t]+-c[ \\t]+(.+)$");

    public static String extract(String command) {
        if (TimerCommandType.fromCommand(command) != TimerCommandType.ROOT_SHELL) {
            throw new IllegalArgumentException("仅支持单行 su -c <命令>");
        }
        if (command.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("命令不能包含空字符");
        }
        Matcher matcher = COMMAND.matcher(TimerCommandType.normalize(command));
        if (!matcher.matches()) {
            throw new IllegalArgumentException("仅支持 su -c <命令>，不支持交互式 su 或其他 su 参数");
        }
        String shell = Objects.requireNonNull(matcher.group(1)).trim();
        if (shell.startsWith("\"") || shell.startsWith("'")) {
            shell = unwrap(shell);
        }
        if (shell.trim().isEmpty() || shell.startsWith("-")) {
            throw new IllegalArgumentException("执行的命令不能为空或以选项开头");
        }
        return shell;
    }

    private static String unwrap(String shell) {
        StringBuilder content = new StringBuilder();
        char quote = 0;
        for (int index = 0; index < shell.length(); index++) {
            char current = shell.charAt(index);
            if (current == '\\' && quote != '\'') {
                if (index + 1 == shell.length()) {
                    throw new IllegalArgumentException("命令末尾的转义符不完整");
                }
                char next = shell.charAt(index + 1);
                if (quote == 0 || next == '"' || next == '\\' || next == '$' || next == '`') {
                    content.append(next);
                    index++;
                } else {
                    content.append(current);
                }
            } else if (current == quote) {
                quote = 0;
            } else if (quote == 0 && (current == '\'' || current == '"')) {
                quote = current;
            } else if (quote == 0 && (Character.isWhitespace(current)
                    || ";&|<>()".indexOf(current) >= 0)) {
                throw new IllegalArgumentException("请将完整的 ROOT 命令放在同一组引号内");
            } else {
                content.append(current);
            }
        }
        if (quote != 0) {
            throw new IllegalArgumentException("命令引号未闭合");
        }
        return content.toString();
    }
}

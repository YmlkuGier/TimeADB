package com.ymlku.shell;

import com.ymlku.R;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public enum TimerCommandType {
    ROOT_SHELL,
    ADB,
    CUSTOM;

    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final Pattern COMMAND_PREFIX = Pattern.compile("^(adb|su)(?=\\s|$)");

    public static TimerCommandType fromCommand(String command) {
        if (command == null || LINE_BREAK.matcher(command).find()) {
            return CUSTOM;
        }

        Matcher prefix = COMMAND_PREFIX.matcher(command.trim());
        if (prefix.find()) {
            return "adb".equals(prefix.group(1)) ? ADB : ROOT_SHELL;
        }
        return CUSTOM;
    }

    public int labelResId() {
        switch (this) {
            case ROOT_SHELL:
                return R.string.command_type_root;
            case ADB:
                return R.string.command_type_adb;
            default:
                return R.string.command_type_custom;
        }
    }

    public static boolean supportsExecution(String command) {
        try {
            switch (fromCommand(command)) {
                case ADB:
                    AdbShellCommand.extract(command);
                    return true;
                case ROOT_SHELL:
                    RootShellCommand.extract(command);
                    return true;
                default:
                    return false;
            }
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}

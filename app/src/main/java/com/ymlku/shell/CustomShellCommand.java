package com.ymlku.shell;

public final class CustomShellCommand {
    private static final String ADB_FUNCTION =
            "adb() {\n"
                    + "  if [ \"$1\" != shell ]; then\n"
                    + "    echo '脚本中的 adb 仅支持本机 adb shell，不支持电脑端命令或设备选择参数' >&2\n"
                    + "    return 2\n"
                    + "  fi\n"
                    + "  shift\n"
                    + "  case \"$1\" in\n"
                    + "    ''|-*) echo 'adb shell 命令不能为空或以选项开头' >&2; return 2;;\n"
                    + "  esac\n"
                    + "  if [ \"$#\" -eq 1 ]; then ( /system/bin/sh -c \"$1\" );"
                    + " else ( \"$@\" ); fi\n"
                    + "}\n";

    private CustomShellCommand() {
    }

    public static void validate(String command) {
        if (command == null || command.indexOf('\0') >= 0
                || TimerCommandType.normalize(command).isEmpty()) {
            throw new IllegalArgumentException("自定义命令不能为空或包含空字符");
        }
    }

    public static String script(String command) {
        validate(command);
        return "set -e\n" + ADB_FUNCTION + command.replace("\r\n", "\n").replace('\r', '\n');
    }
}

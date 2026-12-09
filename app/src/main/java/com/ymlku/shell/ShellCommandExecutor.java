package com.ymlku.shell;

import android.os.Bundle;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class ShellCommandExecutor {
    private static final int OUTPUT_LIMIT = 32768;

    public static Bundle execute(String... command) {
        return execute(30, command);
    }

    static Bundle execute(int timeoutSeconds, String... command) {
        Bundle result = new Bundle();
        Process process = null;
        ExecutorService reader = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "shell-output");
            thread.setDaemon(true);
            return thread;
        });
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            process.getOutputStream().close();
            InputStream output = process.getInputStream();
            Future<String> captured = reader.submit(() -> readOutput(output));
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                result.putInt("exit_code", -1);
                result.putString("output", "命令执行超过 " + timeoutSeconds + " 秒，已终止");
            } else {
                result.putInt("exit_code", process.exitValue());
                try {
                    result.putString("output", captured.get(2, TimeUnit.SECONDS));
                } catch (InterruptedException exception) {
                    throw exception;
                } catch (Exception exception) {
                    result.putString("output", "输出读取超时，命令可能启动了后台进程");
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            result.putInt("exit_code", -1);
            result.putString("output", "命令执行被中断，结果未知");
        } catch (Exception exception) {
            result.putInt("exit_code", -1);
            result.putString("output", exception.toString());
        } finally {
            if (process != null) {
                if (process.isAlive()) {
                    process.destroyForcibly();
                }
                try {
                    process.getInputStream().close();
                } catch (IOException exception) {
                    result.putBoolean("output_closed", false);
                }
            }
            reader.shutdownNow();
        }
        return result;
    }

    private static String readOutput(InputStream input) throws IOException {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        boolean truncated = false;
        while ((count = input.read(buffer)) != -1) {
            int remaining = OUTPUT_LIMIT - captured.size();
            if (count > remaining) {
                truncated = true;
            }
            if (remaining > 0) {
                captured.write(buffer, 0, Math.min(count, remaining));
            }
        }
        return new String(captured.toByteArray(), StandardCharsets.UTF_8)
                + (truncated ? "\n[输出已截断]" : "");
    }
}

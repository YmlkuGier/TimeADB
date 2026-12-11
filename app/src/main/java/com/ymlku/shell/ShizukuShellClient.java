package com.ymlku.shell;

import com.ymlku.ITimerShellService;
import com.ymlku.service.TimerShellService;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import rikka.shizuku.Shizuku;

public final class ShizukuShellClient {
    public static boolean isAuthorized() {
        try {
            return Shizuku.pingBinder() && !Shizuku.isPreV11()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public Bundle execute(Context context, String command) throws Exception {
        CountDownLatch binderReady = new CountDownLatch(1);
        Shizuku.OnBinderReceivedListener listener = binderReady::countDown;
        Shizuku.addBinderReceivedListenerSticky(listener);
        try {
            if (!binderReady.await(8, TimeUnit.SECONDS) || !isAuthorized()) {
                throw new IOException("Shizuku 未启动或未授权，请在设置页授权后重新设置执行时间");
            }
        } finally {
            Shizuku.removeBinderReceivedListener(listener);
        }

        String session = UUID.randomUUID().toString().replace("-", "");
        Shizuku.UserServiceArgs arguments = new Shizuku.UserServiceArgs(
                new ComponentName(context.getPackageName(), TimerShellService.class.getName()))
                .tag(session).daemon(false).processNameSuffix("timer_" + session).version(1);
        CountDownLatch connected = new CountDownLatch(1);
        AtomicReference<ITimerShellService> shell = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        ServiceConnection connection = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                if (binder != null && binder.pingBinder()) {
                    shell.set(ITimerShellService.Stub.asInterface(binder));
                }
                connected.countDown();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                shell.set(null);
                connected.countDown();
            }
        };
        Handler main = new Handler(Looper.getMainLooper());
        main.post(() -> {
            try {
                Shizuku.bindUserService(arguments, connection);
            } catch (RuntimeException exception) {
                failure.set(exception);
                connected.countDown();
            }
        });
        try {
            if (!connected.await(10, TimeUnit.SECONDS) || shell.get() == null) {
                throw new IOException("无法连接 Shizuku shell 服务", failure.get());
            }
            return shell.get().execute(command);
        } finally {
            main.post(() -> {
                try {
                    Shizuku.unbindUserService(arguments, connection, true);
                } catch (RuntimeException exception) {
                    android.util.Log.w("TimeADB", "Unable to unbind Shizuku service", exception);
                }
            });
        }
    }
}

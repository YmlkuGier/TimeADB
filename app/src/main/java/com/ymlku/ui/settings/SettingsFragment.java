package com.ymlku.ui.settings;

import com.ymlku.R;
import com.ymlku.scheduler.TimerTaskScheduler;
import com.ymlku.service.ActiveTaskNotifier;
import com.ymlku.shell.RootShellClient;
import com.ymlku.shell.ShizukuShellClient;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class SettingsFragment extends Fragment {
    private static final int SHIZUKU_PERMISSION = 1;
    private static final String ROOT_STATUS = "root_status";
    private ExecutorService rootWorker;
    private String rootStatus;
    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> refreshStatus());
    private final Shizuku.OnBinderReceivedListener binderReceived = this::refreshStatus;
    private final Shizuku.OnBinderDeadListener binderDead = this::refreshStatus;
    private final Shizuku.OnRequestPermissionResultListener permissionResult =
            (requestCode, grantResult) -> refreshStatus();

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            rootStatus = savedInstanceState.getString(ROOT_STATUS);
        }
        rootWorker = Executors.newSingleThreadExecutor();
        ((TextView) view.findViewById(R.id.root_status)).setText(rootStatus == null
                ? getString(R.string.root_not_checked) : rootStatus);
        view.findViewById(R.id.authorize_root).setOnClickListener(button -> {
            button.setEnabled(false);
            ((TextView) view.findViewById(R.id.root_status)).setText(R.string.root_checking);
            rootWorker.execute(() -> {
                Bundle result = new RootShellClient().execute("su -c id -u");
                view.post(() -> {
                    if (getView() != view) {
                        return;
                    }
                    rootStatus = result.getInt("exit_code", -1) == 0
                            ? getString(R.string.root_authorized)
                            : getString(R.string.root_permission_failed, result.getString("output", ""));
                    ((TextView) view.findViewById(R.id.root_status)).setText(rootStatus);
                    button.setEnabled(true);
                });
            });
        });
        view.findViewById(R.id.authorize_shizuku).setOnClickListener(button -> {
            try {
                if (!Shizuku.pingBinder()) {
                    showMessage(R.string.shizuku_start_first);
                } else if (Shizuku.isPreV11()) {
                    showMessage(R.string.shizuku_update);
                } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                    showMessage(R.string.shizuku_permission_denied);
                } else {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION);
                }
            } catch (RuntimeException exception) {
                showMessage(R.string.shizuku_start_first);
            }
        });
        view.findViewById(R.id.authorize_exact_alarm).setOnClickListener(button -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + requireContext().getPackageName())));
                } catch (android.content.ActivityNotFoundException exception) {
                    showMessage(R.string.exact_alarm_unavailable);
                }
            }
        });
        view.findViewById(R.id.authorize_notifications).setOnClickListener(button -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });
        Shizuku.addBinderReceivedListenerSticky(binderReceived);
        Shizuku.addBinderDeadListener(binderDead);
        Shizuku.addRequestPermissionResultListener(permissionResult);
        refreshStatus();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        View view = getView();
        if (view == null) {
            return;
        }
        boolean connected = Shizuku.pingBinder();
        ((TextView) view.findViewById(R.id.shizuku_status)).setText(
                ShizukuShellClient.isAuthorized() ? R.string.shizuku_authorized
                        : connected ? R.string.shizuku_needs_permission : R.string.shizuku_offline);
        ((TextView) view.findViewById(R.id.exact_alarm_status)).setText(
                new TimerTaskScheduler(requireContext()).hasExactAlarmPermission()
                        ? R.string.exact_alarm_authorized : R.string.exact_alarm_needs_permission);
        boolean notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || requireContext().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        ((TextView) view.findViewById(R.id.notification_status)).setText(notifications
                ? R.string.notifications_authorized : R.string.notifications_optional);
        ActiveTaskNotifier.refresh(requireContext());
    }

    private void showMessage(int message) {
        View view = getView();
        if (view != null) {
            com.google.android.material.snackbar.Snackbar.make(view, message,
                    com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(ROOT_STATUS, rootStatus);
    }

    @Override
    public void onDestroyView() {
        rootWorker.shutdownNow();
        Shizuku.removeBinderReceivedListener(binderReceived);
        Shizuku.removeBinderDeadListener(binderDead);
        Shizuku.removeRequestPermissionResultListener(permissionResult);
        super.onDestroyView();
    }
}

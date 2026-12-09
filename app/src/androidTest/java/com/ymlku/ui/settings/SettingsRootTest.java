package com.ymlku.ui.settings;

import com.ymlku.R;
import com.ymlku.ui.main.MainActivity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class SettingsRootTest {
    @Test
    public void rootPermissionCheckShowsResultAndRestoresItAfterRecreation() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                assertTrue(activity.findViewById(R.id.navigation_settings).performClick());
            });
            scenario.onActivity(activity -> {
                assertTrue(activity.findViewById(R.id.authorize_root).performClick());
                assertFalse(activity.findViewById(R.id.authorize_root).isEnabled());
                assertEquals(activity.getString(R.string.root_checking),
                        ((TextView) activity.findViewById(R.id.root_status)).getText().toString());
            });
            AtomicBoolean finished = new AtomicBoolean();
            long deadline = SystemClock.elapsedRealtime() + 35000;
            while (!finished.get() && SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity(activity -> finished.set(
                        activity.findViewById(R.id.authorize_root).isEnabled()));
                if (!finished.get()) {
                    SystemClock.sleep(100);
                }
            }
            assertTrue("Root 权限检测未在限定时间内完成", finished.get());
            AtomicReference<String> status = new AtomicReference<>();
            scenario.onActivity(activity -> {
                String text = ((TextView) activity.findViewById(R.id.root_status)).getText().toString();
                assertTrue(text, text.equals(activity.getString(R.string.root_authorized))
                        || text.contains("未获得 Root 权限"));
                status.set(text);
            });
            scenario.recreate();
            scenario.onActivity(activity -> assertEquals(status.get(),
                    ((TextView) activity.findViewById(R.id.root_status)).getText().toString()));
        }
    }
}

package com.ymlku.ui.main;

import com.ymlku.R;

import android.content.res.Configuration;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.ymlku.scheduler.TimerTaskScheduler;
import com.ymlku.scheduler.CountdownTaskScheduler;
import com.ymlku.service.ActiveTaskNotifier;
import com.ymlku.ui.countdown.CountdownFragment;
import com.ymlku.ui.settings.SettingsFragment;
import com.ymlku.ui.timer.TimerFragment;

public class MainActivity extends AppCompatActivity {
    private static final String SELECTED_ROUTE = "selected_route";

    private BottomNavigationView bottomNavigation;
    private boolean dismissingDeleteMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        View mainLayout = findViewById(R.id.main_layout);
        boolean lightTheme = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES;
        WindowCompat.getInsetsController(getWindow(), mainLayout)
                .setAppearanceLightNavigationBars(lightTheme);
        ViewCompat.setOnApplyWindowInsetsListener(mainLayout, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(mainLayout);

        bottomNavigation = findViewById(R.id.bottom_navigation);
        bottomNavigation.setOnItemSelectedListener(item -> showRoute(item.getItemId()));

        int selectedRoute = savedInstanceState == null
                ? R.id.navigation_timer
                : savedInstanceState.getInt(SELECTED_ROUTE, R.id.navigation_timer);
        bottomNavigation.setSelectedItemId(selectedRoute);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            Fragment current = getSupportFragmentManager().findFragmentById(R.id.page_container);
            dismissingDeleteMode = current instanceof TimerFragment
                    && ((TimerFragment) current).dismissDeleteModeOutside(event.getRawX(), event.getRawY());
            if (current instanceof CountdownFragment) {
                dismissingDeleteMode = ((CountdownFragment) current)
                        .dismissDeleteModeOutside(event.getRawX(), event.getRawY());
            }
        }
        if (dismissingDeleteMode) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                dismissingDeleteMode = false;
            }
            return true;
        }
        return super.dispatchTouchEvent(event);
    }

    private boolean showRoute(int routeId) {
        Fragment destination;
        String routeTag;
        if (routeId == R.id.navigation_timer) {
            destination = new TimerFragment();
            routeTag = "timer";
        } else if (routeId == R.id.navigation_countdown) {
            destination = new CountdownFragment();
            routeTag = "countdown";
        } else if (routeId == R.id.navigation_settings) {
            destination = new SettingsFragment();
            routeTag = "settings";
        } else {
            return false;
        }

        Fragment current = getSupportFragmentManager().findFragmentById(R.id.page_container);
        if (current == null || !routeTag.equals(current.getTag())) {
            getSupportFragmentManager().beginTransaction()
                    .setReorderingAllowed(true)
                    .replace(R.id.page_container, destination, routeTag)
                    .commit();
        }
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        new TimerTaskScheduler(this).restore(false);
        new CountdownTaskScheduler(this).restore();
        ActiveTaskNotifier.refresh(this);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(SELECTED_ROUTE, bottomNavigation.getSelectedItemId());
        super.onSaveInstanceState(outState);
    }
}

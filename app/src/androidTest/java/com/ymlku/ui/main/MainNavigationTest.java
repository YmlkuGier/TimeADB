package com.ymlku.ui.main;

import com.ymlku.R;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class MainNavigationTest {
    @Test
    public void navigationShowsEachPageAndRestoresSelection() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            assertRoute(scenario, R.id.navigation_timer, R.string.route_timer);

            int[] routeIds = {
                    R.id.navigation_countdown,
                    R.id.navigation_settings,
                    R.id.navigation_timer
            };
            int[] routeNames = {
                    R.string.route_countdown,
                    R.string.route_settings,
                    R.string.route_timer
            };

            for (int routeIndex = 0; routeIndex < routeIds.length; routeIndex++) {
                int routeId = routeIds[routeIndex];
                scenario.onActivity(activity -> {
                    assertTrue(activity.findViewById(routeId).performClick());
                });
                assertRoute(scenario, routeId, routeNames[routeIndex]);

                scenario.recreate();

                assertRoute(scenario, routeId, routeNames[routeIndex]);
            }
        }
    }

    private void assertRoute(ActivityScenario<MainActivity> scenario, int routeId, int routeName) {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        scenario.onActivity(activity -> {
            BottomNavigationView navigation = activity.findViewById(R.id.bottom_navigation);
            TextView pageName = activity.findViewById(R.id.route_name);
            assertEquals(routeId, navigation.getSelectedItemId());
            assertEquals(activity.getString(routeName), pageName.getText().toString());
            assertTrue(pageName.isShown());
        });
    }
}

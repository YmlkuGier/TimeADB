package com.ymlku.data.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class CountdownTaskTest {
    @Test
    public void selectedDurationDoesNotWrapAtMidnight() {
        assertEquals(1L, CountdownTask.durationSeconds(0, 0, 1));
        assertEquals(1800L, CountdownTask.durationSeconds(0, 30, 0));
        long duration = CountdownTask.durationSeconds(25, 4, 59);
        assertEquals(90299L, duration);
        CountdownTask task = new CountdownTask("长倒计时", "", "", duration, "echo hello");
        assertEquals("25:04:59", task.formattedDuration());
    }

    @Test
    public void invalidDurationCannotBeSaved() {
        int[][] invalid = {
                {0, 60, 1}, {1, 0, 60}, {-1, 0, 2}, {0, -1, 1}, {1, 1, -1}
        };
        for (int[] parts : invalid) {
            assertThrows(IllegalArgumentException.class,
                    () -> CountdownTask.durationSeconds(parts[0], parts[1], parts[2]));
        }
        long emptyDraft = CountdownTask.durationSeconds(0, 0, 0);
        assertThrows(IllegalArgumentException.class,
                () -> new CountdownTask("测试", "", "", emptyDraft, "echo hello"));
    }

    @Test
    public void blankRequiredTextIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new CountdownTask("  ", "", "", 1, "echo hello"));
        assertThrows(IllegalArgumentException.class,
                () -> new CountdownTask("标题", "", "", 1, " \n\t"));
    }

    @Test
    public void optionalFieldsCanBeEmptyAndCommandRetainsWhitespace() {
        String command = "  echo first\necho second\n";
        CountdownTask task = new CountdownTask(" 标题 ", "", "", 5, command);
        assertEquals("标题", task.title);
        assertEquals("00:00:05", task.formattedDuration());
        assertEquals(command, task.command);
    }
}

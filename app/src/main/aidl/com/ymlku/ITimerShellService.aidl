package com.ymlku;

import android.os.Bundle;

interface ITimerShellService {
    void destroy() = 16777114;
    Bundle execute(String command) = 1;
}

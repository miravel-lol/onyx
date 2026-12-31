package app.onyx

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @Test fun tdlibLoads() = assertEquals("1.8.73", tdlibVersion())

    @Test fun appStarts() = ActivityScenario.launch(MainActivity::class.java).use {
        assertEquals(Lifecycle.State.RESUMED, it.state)
    }
}

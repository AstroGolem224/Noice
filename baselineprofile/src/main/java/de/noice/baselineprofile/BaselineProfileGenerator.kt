package de.noice.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Baseline-Profile-Generator (P19): deckt die kritischen Nutzer-Journeys ab –
 * Kaltstart in die Listenansicht und Navigation zwischen den Sektionen.
 * Generierung: `./gradlew :app:generateReleaseBaselineProfile` (Gerät nötig).
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = "de.noice.app",
    ) {
        pressHome()
        startActivityAndWait()
        // Listen-Scroll durch die Datumssektionen.
        device.findObject(By.scrollable(true))?.let { list ->
            repeat(3) {
                list.fling(androidx.test.uiautomator.Direction.DOWN)
                device.waitForIdle(500)
            }
        }
        device.waitForIdle(1_000)
    }
}

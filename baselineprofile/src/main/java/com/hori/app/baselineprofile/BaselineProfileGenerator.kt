package com.hori.app.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates a baseline profile by cold-starting Hori a few times and recording
 * which classes are loaded on the way to the first reel.
 *
 * The profile is written to `app/src/release/baseline-prof.txt` (see
 * `saveInSrc = true` in this module's build file) and gets compiled into
 * release APKs, which is what makes cold start and the first swipe noticeably
 * faster without any runtime cost.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(
        packageName = "com.hori.app",
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        // Wait until the activity window is actually on screen so the recorded
        // journey includes the first frame and the first reel.
        device.wait(Until.hasObject(By.pkg("com.hori.app").depth(0)), 5_000)
    }
}

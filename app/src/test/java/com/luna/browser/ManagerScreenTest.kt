package com.luna.browser

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w960dp-h540dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ManagerScreenTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun key(code: Int) {
        ui.runOnIdle {
            ui.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,code))
            ui.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,code))
        }
        ui.waitForIdle()
    }

    @Test fun remoteCanChangeModeAndExit() {
        val a = ui.activity
        shadowOf(a.getSystemService(android.app.ActivityManager::class.java)).setMemoryInfo(
            android.app.ActivityManager.MemoryInfo().apply {
                availMem = 680L shl 20
                totalMem = 2394L shl 20
            })
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        listOf("Cinema","Music","Weather","Gallery","Games","Radio","Calendar","Video").forEach { label ->
            shadowOf(a.packageManager).addResolveInfoForIntent(intent,ResolveInfo().apply {
                nonLocalizedLabel = label
                activityInfo = ActivityInfo().apply {
                    packageName = "org.example." + label.lowercase()
                    name = packageName + ".Main"
                    exported = true
                    enabled = true
                    applicationInfo = ApplicationInfo().also { it.packageName = packageName }
                }
            })
        }
        ui.onNodeWithText("  Luna").performClick()
        ui.onNodeWithText(a.getString(R.string.tm_auto)).assertIsFocused()
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        ui.onNodeWithText(a.getString(R.string.tm_speed)).assertIsFocused()
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        ui.onNodeWithText(a.getString(R.string.tm_speed_d)).assertIsDisplayed()
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        ui.onNodeWithText(a.getString(R.string.tm_eco_d)).assertIsDisplayed()
        ui.waitUntil(5000) { ui.onAllNodesWithText("Calendar").fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle {
            val view = a.window.decorView
            val bitmap = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val output = File("build/reports/manager/dashboard.png")
            output.parentFile?.mkdirs()
            output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        ui.onNodeWithText(a.getString(R.string.tm_confirm)).assertIsDisplayed()
        key(KeyEvent.KEYCODE_DPAD_UP)
        ui.onNodeWithText(a.getString(R.string.tm_confirm)).assertDoesNotExist()
        key(KeyEvent.KEYCODE_BACK)
        ui.onNodeWithText("  Luna").assertIsDisplayed()
        ui.onNodeWithText("  Luna").performClick()
        ui.onNodeWithText(a.getString(R.string.tm_eco)).assertIsFocused()
        ui.waitUntil(5000) { ui.onAllNodesWithText("Calendar").fetchSemanticsNodes().isNotEmpty() }
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        ui.onNode(isFocused()).assert(hasText("Gallery") or hasText("Games") or hasText("Calendar") or hasText("Cinema"))
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        val launched = checkNotNull(shadowOf(a).nextStartedActivity)
        org.junit.Assert.assertEquals(Intent.CATEGORY_LEANBACK_LAUNCHER,launched.categories.single())
        org.junit.Assert.assertTrue(launched.component!!.packageName.startsWith("org.example."))
    }
}

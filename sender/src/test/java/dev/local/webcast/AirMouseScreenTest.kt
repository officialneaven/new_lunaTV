package dev.local.webcast

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File
import androidx.activity.compose.setContent
import com.luna.browser.ui.theme.LunaTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="vi-rVN-w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AirMouseScreenTest {
    @get:Rule val ui = createAndroidComposeRule<AirMouseActivity>()
    private fun snapshot(name:String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val view=ui.activity.window.decorView
            val bmp=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File("build/reports/mobile").mkdirs()
            File("build/reports/mobile/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }
    @Test fun setup() {
        snapshot("air-setup")
        val c=ui.activity
        ui.onNodeWithText(c.getString(R.string.connect)).assertIsNotEnabled()
        ui.onAllNodesWithText(c.getString(R.string.air_pair))[1].assertIsNotEnabled()
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("192.168.50.25:33620")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("123456")
        ui.onAllNodesWithText(c.getString(R.string.air_pair))[1].assertIsEnabled()
    }

    @Test fun padTap() {
        val buffer = MotionBuffer()
        ui.runOnUiThread { ui.activity.setContent { LunaTheme("night",false) { AirPad(buffer,"192.168.50.25:35637") } } }
        snapshot("air-pad")
        ui.onNodeWithText(ui.activity.getString(R.string.air_click)).performClick()
        org.junit.Assert.assertEquals(MouseInput.click,buffer.next())
        ui.onNodeWithText(ui.activity.getString(R.string.air_swipe)).performTouchInput { click() }
        org.junit.Assert.assertEquals(MouseInput.click,buffer.next())
    }

    @Test fun returningFromAnotherAppPreservesMouseUntilDisconnect() {
        val a = ui.activity
        val control = AirControl.shared(a)
        val pad = MotionBuffer()
        ui.runOnIdle {
            control.address = "192.168.50.25:35637"
            control.active = pad
        }
        snapshot("air-connected")
        ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        ui.onNodeWithText(a.getString(R.string.air_click)).assertIsDisplayed().performClick()
        org.junit.Assert.assertEquals(MouseInput.click,pad.next())
        ui.onNodeWithContentDescription(a.getString(R.string.air_disconnect)).performClick()
        ui.runOnIdle {
            org.junit.Assert.assertNull(control.active)
            control.address = ""
        }
    }

    @Test fun taskManagerRequiresConfirmationForOneApp() {
        val activity = ui.activity
        val smart = TvTask("org.smarttube.beta",true,276516)
        val youtube = TvTask("com.google.android.youtube.tv",false,291624)
        val calls = mutableListOf<TvTask?>()
        ui.runOnUiThread {
            activity.setContent {
                LunaTheme("night",false) {
                    androidx.compose.material3.Surface(color = com.luna.browser.ui.theme.Bg) {
                        TaskPanel { stop ->
                            calls.add(stop)
                            listOf(smart,youtube).filterNot { it == stop }
                        }
                    }
                }
            }
        }
        val stop = activity.getString(R.string.air_stop)
        ui.onNodeWithText("SmartTube").assertIsDisplayed()
        ui.onNodeWithText("YouTube").assertIsDisplayed()
        snapshot("air-tasks")
        ui.onAllNodesWithText(stop)[0].performClick()
        ui.onNodeWithText(activity.getString(android.R.string.cancel)).performClick()
        ui.runOnIdle { org.junit.Assert.assertEquals(listOf<TvTask?>(null), calls) }
        ui.onAllNodesWithText(stop)[0].performClick()
        ui.onNode(hasText(stop) and hasAnyAncestor(isDialog())).performClick()
        ui.onNodeWithText("SmartTube").assertDoesNotExist()
        ui.onNodeWithText("YouTube").assertIsDisplayed()
        ui.runOnIdle { org.junit.Assert.assertEquals(listOf(null,smart),calls) }
    }

    @Test fun bubbleExpandsClicksAndCollapsesTwice() {
        val pad = MotionBuffer()
        ui.runOnIdle {
            val bubble = MouseBubble(ui.activity,pad)
            bubble.show()
            try {
                val grip = MouseBubble::class.java.getDeclaredField("grip").apply { isAccessible = true }
                    .get(bubble) as android.widget.TextView
                repeat(2) {
                    grip.performClick()
                    val box = grip.parent.parent as android.widget.LinearLayout
                    box.getChildAt(2).performClick()
                    org.junit.Assert.assertEquals(MouseInput.click,pad.next())
                    grip.performClick()
                    org.junit.Assert.assertEquals(1,(grip.parent as android.widget.LinearLayout).childCount)
                }
            } finally { bubble.close() }
        }
    }
}

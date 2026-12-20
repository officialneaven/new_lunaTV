package dev.local.webcast

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.luna.browser.Screen
import com.luna.browser.data.K
import com.luna.browser.R as L
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "vi-rVN-w390dp-h844dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MobileBrowserTest {
    @get:Rule val ui = createAndroidComposeRule<SendActivity>()

    private fun snapshot(name: String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val view = ui.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            val dir = File("build/reports/mobile").apply { mkdirs() }
            File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun browseFromHome() {
        val phone = ui.activity
        val app = phone.app
        ui.runOnIdle {
            assertFalse(app.store.bool(K.DESKTOP))
            assertEquals(100, app.store.int(K.ZOOM))
        }
        ui.onNodeWithText("Luna").assertIsDisplayed()
        snapshot("home")
        ui.onNodeWithContentDescription(phone.getString(R.string.link)).performClick()
        ui.onNodeWithText(phone.getString(R.string.scan)).assertIsDisplayed()
        ui.runOnIdle { phone.panel = null }
        ui.onNodeWithText(phone.getString(R.string.search)).performClick()
        ui.onNode(hasSetTextAction()).performTextInput("example.org")
        ui.onNode(hasSetTextAction()).performImeAction()
        ui.runOnIdle {
            assertEquals(Screen.Browser, app.screen)
            assertEquals("https://example.org", app.browser.url)
            assertTrue(app.browser.webView.settings.builtInZoomControls)
            assertTrue(app.browser.webView is SwipeWeb)
            app.toggleSplit()
        }
        ui.onNode(hasSetTextAction()).performTextInput("example.net")
        ui.onNode(hasSetTextAction()).performImeAction()
        ui.runOnIdle {
            assertEquals(2, phone.cast.panes().size)
            assertTrue(app.splitOn)
            app.endSplit()
            app.navigate(Screen.Tabs)
        }
        snapshot("tabs")
        ui.onNodeWithContentDescription(phone.getString(L.string.priv_new_tab)).performClick()
        ui.runOnIdle {
            assertTrue(app.tabs.current.isPrivate)
            app.openUrl("https://example.com")
            phone.cast.present(phone.cast.panes())
            assertNull(phone.panel)
            assertFalse(phone.cast.linked)
        }
    }

    @Test fun handoffNeedsConfirmationAndStopsAtNavigation() {
        val phone = ui.activity
        val app = phone.app
        val home = "https://example.org/a"
        val next = "https://example.org/b"
        val requests = mutableListOf<Pair<String, String>>()
        val cast = ui.runOnIdle {
            app.openUrl(home)
            Target.current = Target("192.168.50.25:8765", "A".repeat(43))
            try {
                MobileCast(phone, app) { _, action, body ->
                    requests.add(action to body)
                    org.json.JSONObject().put("ok", true).put("page", if (action == "inbox") "6200\n$next" else "")
                }
            } finally { Target.current = null }
        }
        ui.runOnIdle { cast.gesture(app.browser.webView as SwipeWeb, false) }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(650))
        ui.runOnIdle {
            assertEquals("tabs" to home, requests.first())
            assertTrue(requests.any { it.first == "position" && it.second.endsWith("\n$home") })
            assertTrue(cast.linked)
            app.openUrl(next)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(350))
        ui.runOnIdle {
            assertFalse(cast.linked)
            assertFalse(requests.any { it.second.contains(next) })
            cast.present(cast.panes())
        }
        ui.runOnIdle {
            cast.pause()
            assertFalse(cast.linked)
            app.openUrl(home)
            cast.gesture(app.browser.webView as SwipeWeb, true)
            cast.listen()
        }
        ui.runOnIdle {
            assertTrue(requests.contains("pull" to ""))
            assertEquals(next to 6200, cast.incoming)
            assertEquals(home, app.browser.url)
            cast.accept()
            assertEquals(next, app.browser.url)
            assertNull(cast.incoming)
            cast.pause()
        }
    }

    @Test @Config(qualifiers = "vi-rVN-w740dp-h360dp-land-mdpi")
    fun landscapeAndSettings() {
        val app = ui.activity.app
        snapshot("landscape")
        ui.runOnIdle { app.navigate(Screen.Settings) }
        snapshot("settings")
        ui.onNodeWithText(app.s(L.string.theme_dusk)).performClick()
        ui.runOnIdle {
            assertEquals("dusk", app.store.str(K.THEME))
            app.goHome()
            app.store.recordVisit("Luna", "https://example.org/")
            app.store.addFavorite(com.luna.browser.data.Site("Example", "https://example.org/"))
        }
        ui.onNodeWithText(app.s(L.string.home_continue)).performScrollTo().assertIsDisplayed()
        ui.runOnIdle { app.navigate(Screen.Favorites) }
        ui.onNodeWithText("Example").assertIsDisplayed()
    }
}

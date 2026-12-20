package com.luna.browser

import android.content.*
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.*
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/** Registered only in the personal Web Cast build. The shell can request a short-lived
 * ticket only while the user has an unlocked, foreground receiver with Phone remote on. */
class AirCastProvider : ContentProvider() {
    companion object { internal var visible: AppState? = null }
    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    override fun query(uri: Uri, columns: Array<out String>?, selection: String?,
                       args: Array<out String>?, sortOrder: String?): Cursor {
        check(Binder.getCallingUid() == 2000 && uri.path == "/ticket")
        val result = MatrixCursor(arrayOf("grant"))
        val request = FutureTask<String?> {
            val app = visible ?: return@FutureTask null
            val port = app.remote.port
            if (!app.foreground || app.locked || app.screen == Screen.Profiles || app.store.isGuest ||
                !app.store.bool(com.luna.browser.data.K.PHONE) || port !in 8765..8775) null
            else "$port/" + app.remote.pairing.issueAirTicket()
        }
        Handler(Looper.getMainLooper()).post(request)
        runCatching { request.get(2,TimeUnit.SECONDS) }.getOrNull()?.let { result.addRow(arrayOf(it)) }
        return result
    }
}

package com.clawbot.ai.agent.personal

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.clawbot.ai.baselib.i18n.AppLocaleManager

/** Only the system authorization initiated by the user on the permissions page is carried, and the tool execution does not start the activity. */
class PersonalContextAccessActivity : ComponentActivity() {
    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { finish() }
    private val settings = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { finish() }
    private val documents = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val uris = buildList {
                data?.data?.let(::add)
                data?.clipData?.let { clip -> for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri) }
            }.distinct()
            for (uri in uris) {
                try {
                    PersonalContextDocuments(this).remember(uri, data?.flags ?: 0)
                } catch (_: SecurityException) {
                    // a state of successful leave without temporary authorization; returning to the page will re-read the system authorization list.
                }
            }
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTheme(com.clawbot.ai.baselib.R.style.Theme_ClawBotApp_Permission)
        if (savedInstanceState != null) return
        val id = intent.getStringExtra("capability").orEmpty()
        if (id !in PersonalContextAccess.IDS) { finish(); return }
        setContentView(TextView(this).apply {
            text = "Personal context: information you allow AI to query may be sent to your configured model. Access is optional and can be revoked in Settings."
            setPadding(32, 64, 32, 32)
        })
        try {
            when (id) {
                "notifications" -> settings.launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                "app_usage" -> settings.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")))
                "documents" -> documents.launch(if (intent.getBooleanExtra("directory", false)) {
                    Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                } else {
                    Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                })
                "environment" -> finish()
                else -> requestRuntimeAccess(id)
            }
        } catch (_: android.content.ActivityNotFoundException) {
            settings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun requestRuntimeAccess(id: String) {
        val access = PersonalContextAccess(this)
        if (id == "background_location" && !access.snapshot("location").granted) { finish(); return }
        val permissions = PersonalContextAccess.permissions(id)
        val preferences = getSharedPreferences("personal_context_permissions", Context.MODE_PRIVATE)
        val missing = permissions.filterNot(access::granted)
        val permanentlyDenied = missing.any { preferences.getBoolean(it, false) && !shouldShowRequestPermissionRationale(it) }
        val useSettings = access.snapshot(id).status == "restricted" ||
            (id == "background_location" && Build.VERSION.SDK_INT >= 30) ||
            missing.isEmpty() || permanentlyDenied
        if (useSettings && !(id == "media_visual" && access.snapshot(id).status == "partial")) {
            settings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } else {
            preferences.edit().apply { permissions.forEach { putBoolean(it, true) } }.apply()
            requestPermissions.launch(permissions.toTypedArray())
        }
    }
}

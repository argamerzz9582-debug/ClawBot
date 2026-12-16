package com.clawbot.ai.baselib.permission

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.util.SparseArray
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.clawbot.ai.baselib.R


/**
 * Transparent Activity implementation permission request tool class
 * By initiating a transparent activity to handle permission requests, avoid handling complex permission logic in business activity.
 * When requesting sensitive permissions, display instructions for the purpose at the top (not clickable) and use the system permissions pop-up window directly to get permissions.
 */
class PermissionRequest : Activity() {

    companion object {
        private const val PERMISSION_REQUEST_CODE = 1001
        private const val EXTRA_PERMISSIONS = "extra_permissions"

        private val requestCallbacks = SparseArray<(Map<String, Boolean>) -> Unit>()
        private var requestCode = 0

        /**
         * Description of the purpose of the use of sensitive permissions (consistent with Huawei's "synchronous notification of the purpose of the permission application")
         */
        private val PERMISSION_PURPOSES: Map<String, String> = mapOf(
            android.Manifest.permission.POST_NOTIFICATIONS to "Send you a message notification in time",
            android.Manifest.permission.ACCESS_LOCAL_NETWORK to "To connect your configured LAN computers, model services, and MCP services, or to access ClawBot via a local area network",
            android.Manifest.permission.BLUETOOTH_CONNECT to "To connect Bluetooth devices to provide related services",
            android.Manifest.permission.BLUETOOTH_SCAN to "To scan and discover Bluetooth devices",
            android.Manifest.permission.RECORD_AUDIO to "Capture sound when you actively use voice input, voice wake-up, or voice-to-texting",
            android.Manifest.permission.READ_MEDIA_IMAGES to "For reading pictures to achieve image recognition, screenshot detection and other functions",
            android.Manifest.permission.READ_MEDIA_AUDIO to "Used to read the local MP3 you actively selected as a reminder alarm ringtone",
            android.Manifest.permission.READ_EXTERNAL_STORAGE to "For reading the local MP3 of your active selection on Android 12 and below",
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE to "To save files, download installation packages, etc.",
            android.Manifest.permission.WRITE_SETTINGS to "Functions related to problem checking and system setup",
            android.Manifest.permission.ACCESS_COARSE_LOCATION to "To obtain approximate location information to provide location-related services",
            android.Manifest.permission.ACCESS_FINE_LOCATION to "To obtain accurate location information to provide location-related services",
            android.Manifest.permission.CAMERA to "In order to achieve functions such as scanning code and image transfer text",
            android.Manifest.permission.READ_CALENDAR to "Read calendars and schedules when you actively call the calendar feature",
            android.Manifest.permission.WRITE_CALENDAR to "Create or modify schedules when you actively call calendar functionality",
        )

        /**
         * Request permission
         * @param context Context
         * @param permissions require an array of permissions to request
         * @param callback permission request results callback
         */
        fun requestPermissions(
            context: Context,
            permissions: Array<String>,
            callback: (Map<String, Boolean>) -> Unit
        ) {
            requestCode++
            requestCallbacks.put(requestCode, callback)

            val intent = Intent(context, PermissionRequest::class.java)
                .putExtra(EXTRA_PERMISSIONS, permissions)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        /**
         * Check if the specified permissions have been granted
         * @param context Context
         * @param permission name
         * @return is authorized
         */
        fun isPermissionGranted(context: Context, permission: String): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }

        internal fun getPurposeForPermission(permission: String): String? = PERMISSION_PURPOSES[permission]
    }

    private var currentRequestCode = 0
    private var pendingPermissionsToRequest: Array<String> = emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTheme(R.style.Theme_ClawBotApp_Permission)

        val permissions = intent.getStringArrayExtra(EXTRA_PERMISSIONS)
        if (permissions == null || permissions.isEmpty()) {
            Handler().postDelayed({ finish() }, 1000)
            return
        }

        currentRequestCode = requestCode

        // Check if you have authority.
        val permissionsToRequest = permissions.filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

        if (permissionsToRequest.isEmpty()) {
            onRequestPermissionsResult(
                PERMISSION_REQUEST_CODE,
                permissions,
                IntArray(permissions.size) { PackageManager.PERMISSION_GRANTED })
        } else {
            pendingPermissionsToRequest = permissionsToRequest
            showPermissionPurposeDialogThenRequest(permissionsToRequest)
        }
    }

    /**
     * Display permissions at the top with instructions (shown only, not clickable) and call the system permission request directly.
     */
    private fun showPermissionPurposeDialogThenRequest(permissionsToRequest: Array<String>) {
        val purposeLines = permissionsToRequest.mapNotNull { permission ->
            getPurposeForPermission(permission)?.let { purpose ->
                "${getPermissionLabelShort(permission)}$purpose"
            }
        }
        if (purposeLines.isNotEmpty()) {
            setContentView(R.layout.permission_request_top_info)
            findViewById<TextView>(R.id.permission_info).text = purposeLines.joinToString("\n\n")
        }
        // Direct use of the system to obtain permissions (no custom buttons)
        window.decorView.post { doRequestPermissions(pendingPermissionsToRequest) }
    }

    private fun doRequestPermissions(permissions: Array<String>) {
        ActivityCompat.requestPermissions(this, permissions, PERMISSION_REQUEST_CODE)
    }

    /** Short tag (with colon) for permissions, used for "XXX permissions instructions:" */
    private fun getPermissionLabelShort(permission: String): String {
        return when (permission) {
            android.Manifest.permission.POST_NOTIFICATIONS -> "Notice permission to use the instructions:"
            android.Manifest.permission.ACCESS_LOCAL_NETWORK -> "Description of the use of local area network permissions:"
            android.Manifest.permission.BLUETOOTH_CONNECT -> "Bluetooth connection permissions instructions:"
            android.Manifest.permission.BLUETOOTH_SCAN -> "Bluetooth Scan permissions:"
            android.Manifest.permission.RECORD_AUDIO -> "Instructions for the use of microphone permissions:"
            android.Manifest.permission.READ_MEDIA_IMAGES -> "Read the image permissions instructions:"
            android.Manifest.permission.READ_MEDIA_AUDIO -> "Instructions for the use of audio permissions:"
            android.Manifest.permission.READ_EXTERNAL_STORAGE -> "Read the instructions for the use of storage permissions:"
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE -> "Write the instructions for the use of storage permissions:"
            android.Manifest.permission.WRITE_SETTINGS -> "Write a description of the use of the set permissions:"
            android.Manifest.permission.ACCESS_COARSE_LOCATION -> "Description of the approximate location permission:"
            android.Manifest.permission.ACCESS_FINE_LOCATION -> "Precise location permissions:"
            android.Manifest.permission.CAMERA -> "Instructions for use of the camera:"
            android.Manifest.permission.READ_CALENDAR -> "Calendar read permissions are used instructions:"
            android.Manifest.permission.WRITE_CALENDAR -> "Calendar writes permissions to use the instructions:"
            else -> "Instructions for the use of authority:"
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        val resultMap = mutableMapOf<String, Boolean>()
        permissions.forEachIndexed { index, permission ->
            resultMap[permission] = grantResults[index] == PackageManager.PERMISSION_GRANTED
        }

        // Retrored results
        requestCallbacks.get(currentRequestCode)?.invoke(resultMap)
        requestCallbacks.remove(currentRequestCode)

        // Close the transparency
        finish()
    }
}

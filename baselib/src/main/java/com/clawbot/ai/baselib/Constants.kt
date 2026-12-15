package com.clawbot.ai.baselib

import com.clawbot.ai.baselib.util.FileUtil
import java.io.File

object Constants {
    // Document related
    const val APP_ICON_FILENAME_PREFIX = "app_icon_"//Third-party app app icon prefix
    const val SCREENSHOT_PREFIX = "screenshot_"//Screen capture file prefix

    val APP_ICON_DIR = File(BaseApplication.instance.filesDir, "app_icon")//Third-party app icon directory
    val SCREENSHOT_DIR = File(BaseApplication.instance.filesDir, "screenshot")//Screen-storage
    val CASE_FILE_DIR = File(BaseApplication.instance.filesDir, "caseFile")

    init {
        FileUtil.ensureDir(APP_ICON_DIR)
        FileUtil.ensureDir(SCREENSHOT_DIR)
        FileUtil.ensureDir(CASE_FILE_DIR)

    }


    // Time-related
    const val ONE_SECOND_MS = 1000L
    const val ONE_MINUTE_MS = 60 * ONE_SECOND_MS
    const val ONE_HOUR_MS = 60 * ONE_MINUTE_MS
    const val ONE_DAY_MS = 24 * ONE_HOUR_MS
}

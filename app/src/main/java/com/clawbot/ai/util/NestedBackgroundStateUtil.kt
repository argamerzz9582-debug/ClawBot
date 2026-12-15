package com.clawbot.ai.util

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.Lifecycle.Event.ON_START
import androidx.lifecycle.Lifecycle.Event.ON_STOP

/**
 * Pre-App Background Status Monitor Tool Class
 */
class NestedBackgroundStateUtil private constructor() : Application.ActivityLifecycleCallbacks, LifecycleObserver {
    private var listener: NestedBackgroundStateListener? = null
    @Volatile private var activityCount = 0
    private var isInBackground = false

    fun hasVisibleActivity(): Boolean = activityCount > 0

    companion object {
        @Volatile
        private var INSTANCE: NestedBackgroundStateUtil? = null

        fun getInstance(): NestedBackgroundStateUtil {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: NestedBackgroundStateUtil().also { INSTANCE = it }
            }
        }

        /**
         * Add an app front background status monitor
         * @param listener Front background status listener
         */
        fun addAppStateChangedListener(listener: NestedBackgroundStateListener) {
            val instance = getInstance()
            instance.listener = listener
        }

        /**
         * Remove the front background status monitor for the app
         * @param listener needs to be removed
         */
        fun removeAppStateChangedListener(listener: NestedBackgroundStateListener) {
            val instance = getInstance()
            if (instance.listener == listener) {
                instance.listener = null
            }
        }

        /**
         * Initialization of listeners
         * Examples of @param application applications
         */
        fun init(application: Application) {
            val instance = getInstance()
            application.registerActivityLifecycleCallbacks(instance)
            ProcessLifecycleOwner.get().lifecycle.addObserver(instance)
        }
    }

    @OnLifecycleEvent(ON_START)
    fun onMoveToForeground() {
        if (isInBackground) {
            isInBackground = false
            listener?.onExitNestedBackground()
        }
    }

    @OnLifecycleEvent(ON_STOP)
    fun onMoveToBackground() {
        if (activityCount == 0 && !isInBackground) {
            isInBackground = true
            listener?.onEnterNestedBackground()
        }
    }

    override fun onActivityStarted(activity: Activity) {
        activityCount++
        if (isInBackground) {
            isInBackground = false
            listener?.onExitNestedBackground()
        }
    }

    override fun onActivityStopped(activity: Activity) {
        activityCount--
        if (activityCount == 0 && !isInBackground) {
            isInBackground = true
            listener?.onEnterNestedBackground()
        }
    }

    // Other Unwanted Life Cycle Methods
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}

    /**
     * Front background status monitor interface
     */
    interface NestedBackgroundStateListener {
        /**
         * Call when entering the background
         */
        fun onEnterNestedBackground()

        /**
         * Call when exiting the background into the foreground
         */
        fun onExitNestedBackground()
    }
}

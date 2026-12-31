package com.monitorbox.lite.data.media

import android.service.notification.NotificationListenerService

/**
 * Android requires a bound NotificationListenerService component in order to call
 * MediaSessionManager.getActiveSessions() and read music playing on the phone.
 */
class MediaNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        PhoneMediaMonitor.attach(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        PhoneMediaMonitor.refreshPermissionState(applicationContext)
    }
}

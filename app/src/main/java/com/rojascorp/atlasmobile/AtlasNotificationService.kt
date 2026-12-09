package com.rojascorp.atlasmobile

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AtlasNotificationService : NotificationListenerService() {

    private lateinit var db: AtlasDbHelper

    override fun onCreate() {
        super.onCreate()
        db = AtlasDbHelper(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: return
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()

        // En grupos de WhatsApp, convTitle trae el nombre del grupo y title trae "Grupo: Remitente" o remitente
        val groupName = convTitle ?: title.substringBefore(":").trim()
        val sender = if (title.contains(":")) title.substringAfter(":").trim() else title

        if (text.isNotEmpty() && !text.contains("mensajes nuevos")) {
            db.insertWaMessage(groupName, sender, text, sbn.postTime)
        }
    }
}

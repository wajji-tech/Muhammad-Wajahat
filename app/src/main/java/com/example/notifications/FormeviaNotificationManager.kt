package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.CoachingMessage
import com.example.data.model.CoachingPlan
import com.example.data.model.ProgressReport

object FormeviaNotificationManager {
  const val EXTRA_NAV_ROUTE = "extra_nav_route"
  const val ROUTE_HOME = "home"
  const val ROUTE_COACHING = "coaching"

  private const val CHANNEL_PLANS = "formevia_coaching_plans"
  private const val CHANNEL_MESSAGES = "formevia_coach_messages"
  private const val CHANNEL_REPORTS = "formevia_progress_reports"
  private const val TAG = "FormeviaNotify"

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return

    val channels =
      listOf(
        NotificationChannel(
          CHANNEL_PLANS,
          "New Workout Plans",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Alerts when your Coach assigns a new training plan."
        },
        NotificationChannel(
          CHANNEL_MESSAGES,
          "Coach Messages",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Direct chat notifications from your Formevia Coach."
        },
        NotificationChannel(
          CHANNEL_REPORTS,
          "Progress Reports",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Notifications when your Coach sends a new progress summary."
        },
      )
    manager.createNotificationChannels(channels)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun showNewPlanNotification(context: Context, plan: CoachingPlan) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val title = "New Workout Plan: ${plan.title}"
    val body =
      "Assigned by ${plan.coachName.ifBlank { "your Coach" }} • ${plan.scheduleLabel}"
    postNotification(
      context = context,
      channelId = CHANNEL_PLANS,
      notificationId = ("plan_${plan.id}").hashCode(),
      title = title,
      body = body,
      targetRoute = ROUTE_COACHING,
    )
  }

  fun showCoachMessageNotification(context: Context, message: CoachingMessage) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val title = "Message from ${message.senderName.ifBlank { "Coach" }}"
    val body = message.body
    postNotification(
      context = context,
      channelId = CHANNEL_MESSAGES,
      notificationId = ("msg_${message.id}").hashCode(),
      title = title,
      body = body,
      targetRoute = ROUTE_COACHING,
    )
  }

  fun showProgressReportNotification(context: Context, report: ProgressReport) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)

    val title = "Progress Report: ${report.title}"
    val body = "From ${report.coachName.ifBlank { "Coach" }} • Tap to review & export PDF"
    postNotification(
      context = context,
      channelId = CHANNEL_REPORTS,
      notificationId = ("rep_${report.id}").hashCode(),
      title = title,
      body = body,
      targetRoute = ROUTE_HOME,
    )
  }

  private fun postNotification(
    context: Context,
    channelId: String,
    notificationId: Int,
    title: String,
    body: String,
    targetRoute: String,
  ) {
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_NAV_ROUTE, targetRoute)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification_formevia)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    try {
      NotificationManagerCompat.from(context).notify(notificationId, notification)
    } catch (e: SecurityException) {
      Log.w(TAG, "Notification permission missing when posting notification", e)
    }
  }
}

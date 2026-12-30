package expo.modules.t3tailcat

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.facebook.react.bridge.Arguments
import com.facebook.react.common.LifecycleState
import com.facebook.react.jstasks.HeadlessJsTaskConfig
import com.facebook.react.jstasks.HeadlessJsTaskContext
import java.util.UUID

class BackgroundConnectionService : Service() {
  private var taskContext: HeadlessJsTaskContext? = null
  private var taskId: Int? = null
  private var taskToken: String? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    BackgroundConnectionManager.initialize(this)
    if (intent?.action == ACTION_STOP) {
      BackgroundConnectionManager.setEnabled(false)
      stopSelf()
      return START_NOT_STICKY
    }
    if (!BackgroundConnectionManager.mayStartService()) {
      stopSelf()
      return START_NOT_STICKY
    }
    try {
      val stopIntent = PendingIntent.getService(this, 1,
        Intent(this, BackgroundConnectionService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
      val notification = NotificationCompat.Builder(this, BackgroundConnectionManager.CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
        .setContentTitle(BackgroundConnectionManager.text("title"))
        .setContentText(BackgroundConnectionManager.text("body"))
        .setStyle(NotificationCompat.BigTextStyle().bigText(BackgroundConnectionManager.text("body")))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .addAction(0, BackgroundConnectionManager.text("stop"), stopIntent)
      packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
        notification.setContentIntent(PendingIntent.getActivity(this, 2, launch,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
      }
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification.build(),
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0)
      BackgroundConnectionManager.serviceStarted(this, ::onVisibilityChanged)
    } catch (_: Exception) {
      BackgroundConnectionManager.fail("service_start_failed")
      stopSelf()
    }
    return START_NOT_STICKY
  }

  private fun onVisibilityChanged(visible: Boolean) {
    try {
      val react = BackgroundConnectionManager.reactContext
        ?: throw IllegalStateException("react_context_unavailable")
      if (visible) {
        // Application.onActivityResumed runs after React has resumed ordinary timers.
        if (react.lifecycleState == LifecycleState.RESUMED) finishOwnTask()
      } else if (taskId == null) {
        check(react.hasActiveReactInstance()) { "react_context_unavailable" }
        val token = UUID.randomUUID().toString()
        val tasks = HeadlessJsTaskContext.getInstance(react)
        taskToken = token
        taskContext = tasks
        BackgroundConnectionManager.taskStarted(this, token)
        val data = Arguments.createMap().apply { putString("token", token) }
        // Unlike HeadlessJsTaskService, this does not acquire a wake lock.
        taskId = tasks.startTask(HeadlessJsTaskConfig(BackgroundConnectionManager.TASK_NAME, data, 0, true))
      }
    } catch (_: Exception) {
      BackgroundConnectionManager.fail("background_runtime_failed")
      stopSelf()
    }
  }

  private fun finishOwnTask() {
    val tasks = taskContext
    val id = taskId
    val token = taskToken
    taskContext = null
    taskId = null
    taskToken = null
    if (token != null) BackgroundConnectionManager.taskFinished(this, token)
    if (tasks != null && id != null) tasks.finishTask(id)
  }

  override fun onDestroy() {
    val cleanup = BackgroundConnectionManager.serviceStopped(this)
    val tasks = taskContext
    val id = taskId
    val token = taskToken
    taskContext = null
    taskId = null
    taskToken = null
    val finish = Runnable {
      if (token != null) BackgroundConnectionManager.taskFinished(this, token)
      if (tasks != null && id != null) tasks.finishTask(id)
    }
    // Publish suspension and drain this module's old handles before pausing JS timers.
    if (cleanup != null && !cleanup.isCompleted) {
      cleanup.invokeOnCompletion { Handler(Looper.getMainLooper()).post(finish) }
    } else {
      finish.run()
    }
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    super.onDestroy()
  }

  companion object {
    const val ACTION_STOP = "expo.modules.t3tailcat.STOP_BACKGROUND_CONNECTIONS"
    private const val NOTIFICATION_ID = 7304
  }
}

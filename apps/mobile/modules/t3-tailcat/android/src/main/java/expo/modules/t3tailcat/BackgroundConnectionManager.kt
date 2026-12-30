package expo.modules.t3tailcat

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.bridge.ReactContext
import com.facebook.react.common.LifecycleState
import com.t3tools.tailcat.mobile.Mobile
import java.lang.ref.WeakReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal object BackgroundConnectionManager {
  const val CHANNEL_ID = "t3-background-connections"
  const val TASK_NAME = "T3BackgroundConnection"
  private const val PREFERENCES = "t3-background-connections"
  private lateinit var context: Context
  private var react = WeakReference<ReactContext>(null)
  private var reactLifecycleObserver: LifecycleEventListener? = null
  private val listeners = mutableSetOf<() -> Unit>()
  private val suspendListeners = mutableSetOf<() -> List<String>>()
  private val cleanup = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val main = Handler(Looper.getMainLooper())
  private var registered = false
  private var startedActivities = 0
  @Volatile private var visible = false
  private val ownership = BackgroundConnectionOwnership()
  val running get() = ownership.running
  @Volatile private var startPending = false
  private var errorCode: String? = null
  private var visibilityListener: ((Boolean) -> Unit)? = null
  private var lastCleanup: Job? = null
  private var startTimeout: Runnable? = null
  private val preferences get() = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
  val enabled get() = preferences.getBoolean("enabled", false)
  val connectionsAllowed get() = visible || running || startPending
  val reactContext get() = react.get()

  fun initialize(context: Context, reactContext: ReactContext? = null) {
    this.context = context.applicationContext
    if (!registered) {
      registered = true
      (this.context as Application).registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) { startedActivities++; setVisible(true) }
        override fun onActivityResumed(activity: Activity) { startedActivities = maxOf(1, startedActivities); setVisible(true) }
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) {
          startedActivities = maxOf(0, startedActivities - 1)
          if (startedActivities == 0 && !activity.isChangingConfigurations) setVisible(false)
        }
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
      })
    }
    if (reactContext != null) {
      if (react.get() !== reactContext) {
        reactLifecycleObserver?.let { react.get()?.removeLifecycleEventListener(it) }
        react = WeakReference(reactContext)
        reactLifecycleObserver = object : LifecycleEventListener {
          override fun onHostResume() {
            main.post {
              if (react.get() === reactContext && visible) {
                visibilityListener?.invoke(true)
                changed()
              }
            }
          }
          override fun onHostPause() = Unit
          override fun onHostDestroy() = Unit
        }.also(reactContext::addLifecycleEventListener)
      }
      if (reactContext.lifecycleState == LifecycleState.RESUMED) {
        startedActivities = maxOf(1, startedActivities)
        setVisible(true)
      }
    }
  }

  fun observe(listener: () -> Unit, onSuspend: () -> List<String>): () -> Unit {
    listeners.add(listener)
    suspendListeners.add(onSuspend)
    return { listeners.remove(listener); suspendListeners.remove(onSuspend) }
  }

  fun state(): Map<String, Any?> = mapOf("enabled" to enabled, "running" to running,
    "starting" to startPending, "appVisible" to visible, "taskToken" to ownership.taskToken, "errorCode" to errorCode)

  fun taskStarted(owner: Any, token: String) {
    if (ownership.taskStarted(owner, token)) changed()
  }

  fun taskFinished(owner: Any, token: String) {
    if (ownership.taskFinished(owner, token)) changed()
  }

  fun configure(title: String, body: String, stop: String, channelName: String) {
    require(listOf(title, body, stop, channelName).all { it.isNotBlank() && it.length <= 512 })
    preferences.edit().putString("title", title).putString("body", body).putString("stop", stop).apply()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW)
      channel.setSound(null, null)
      channel.setShowBadge(false)
      context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
  }

  fun text(key: String): String = preferences.getString(key, null)
    ?: throw IllegalStateException("notification_configuration_missing")

  private fun notificationsAllowed(): Boolean {
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
      context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
  }

  private fun clearStart() {
    startPending = false
    startTimeout?.let(main::removeCallbacks)
    startTimeout = null
  }

  fun setEnabled(value: Boolean) {
    if (!value) {
      preferences.edit().putBoolean("enabled", false).apply()
      clearStart()
      ownership.disable()
      errorCode = null
      changed()
      context.stopService(Intent(context, BackgroundConnectionService::class.java))
      return
    }
    check(visible) { "app_not_visible" }
    check(notificationsAllowed()) { "notifications_not_allowed" }
    preferences.edit().putBoolean("enabled", true).apply()
    start()
  }

  private fun start() {
    if (running || startPending) return
    if (!notificationsAllowed()) { fail("notifications_not_allowed"); return }
    startPending = true
    errorCode = null
    val timeout = Runnable { if (startPending) fail("service_start_timeout") }
    startTimeout = timeout
    main.postDelayed(timeout, 4_000)
    try {
      ContextCompat.startForegroundService(context, Intent(context, BackgroundConnectionService::class.java))
    } catch (_: Exception) {
      fail("service_start_failed")
      throw IllegalStateException("service_start_failed")
    }
    changed()
  }

  private fun setVisible(value: Boolean) {
    visible = value
    if (value && enabled && react.get()?.hasActiveReactInstance() == true) {
      try { start() } catch (_: Exception) { /* Reported through state. */ }
    }
    visibilityListener?.invoke(value)
    changed()
  }

  fun mayStartService() = enabled && (visible || startPending)

  fun serviceStarted(owner: Any, onVisibility: (Boolean) -> Unit) {
    ownership.serviceStarted(owner)
    visibilityListener = onVisibility
    clearStart()
    errorCode = null
    onVisibility(visible)
    changed()
  }

  fun serviceStopped(owner: Any): Job? {
    if (!ownership.serviceStopped(owner)) return null
    visibilityListener = null
    clearStart()
    return changed()
  }

  fun detachReact(reactContext: ReactContext?) {
    if (reactContext == null || react.get() !== reactContext) return
    visible = false
    ownership.disable()
    clearStart()
    reactLifecycleObserver?.let(reactContext::removeLifecycleEventListener)
    reactLifecycleObserver = null
    react.clear()
    changed()
    context.stopService(Intent(context, BackgroundConnectionService::class.java))
  }

  fun fail(code: String) {
    preferences.edit().putBoolean("enabled", false).apply()
    clearStart()
    ownership.disable()
    errorCode = code
    changed()
  }

  private fun changed(): Job? {
    listeners.toList().forEach { listener -> runCatching { listener() } }
    if (!connectionsAllowed) closeHandles(suspendListeners.toList().flatMap { it() })
    return lastCleanup
  }

  fun closeHandles(handles: List<String>): Job? {
    if (handles.isEmpty()) return lastCleanup
    val previous = lastCleanup
    return cleanup.launch {
      previous?.join()
      handles.forEach { handle -> runCatching { Mobile.close(handle) } }
    }.also { lastCleanup = it }
  }
}

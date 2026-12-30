package expo.modules.t3tailcat

import android.util.Log
import com.facebook.react.ReactApplication
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.UiThreadUtil
import com.t3tools.tailcat.mobile.Mobile
import expo.modules.kotlin.functions.Coroutine
import expo.modules.kotlin.functions.Queues
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class T3TailcatModule : Module() {
  private val lock = Any()
  private val handles = mutableSetOf<String>()
  private var destroyed = false
  private var boundReactContext: ReactContext? = null
  private var removeBackgroundObserver: (() -> Unit)? = null

  private fun drainHandles(): List<String> {
    val active = synchronized(lock) { handles.toList().also { handles.clear() } }
    if (active.isNotEmpty()) runCatching { sendEvent("onHandlesClosed", mapOf("handles" to active)) }
    return active
  }

  override fun definition() = ModuleDefinition {
    Name("T3Tailcat")
    Events("onBackgroundConnectionState", "onHandlesClosed")
    Function("isHandleOpen") { handle: String -> synchronized(lock) { !destroyed && handles.contains(handle) } }

    OnCreate {
      val context = appContext.reactContext ?: return@OnCreate
      val react = (context as? ReactContext)
        ?: (context.applicationContext as? ReactApplication)?.reactHost?.currentReactContext
        ?: return@OnCreate
      boundReactContext = react
      UiThreadUtil.runOnUiThread {
        if (synchronized(lock) { destroyed }) return@runOnUiThread
        BackgroundConnectionManager.initialize(react, react)
        removeBackgroundObserver = BackgroundConnectionManager.observe(
          { sendEvent("onBackgroundConnectionState", BackgroundConnectionManager.state()) },
          ::drainHandles,
        )
      }
    }

    AsyncFunction("getBackgroundConnectionState") { BackgroundConnectionManager.state() }
      .runOnQueue(Queues.MAIN)

    AsyncFunction("configureBackgroundConnection") { title: String, body: String, stop: String, channel: String ->
      BackgroundConnectionManager.configure(title, body, stop, channel)
    }.runOnQueue(Queues.MAIN)

    AsyncFunction("setBackgroundConnectionEnabled") { enabled: Boolean ->
      BackgroundConnectionManager.setEnabled(enabled)
      BackgroundConnectionManager.state()
    }.runOnQueue(Queues.MAIN)

    AsyncFunction("createIdentity").Coroutine { ->
      withContext(Dispatchers.IO) { Mobile.createIdentity() }
    }

    AsyncFunction("open").Coroutine { address: String, remotePort: Int, identity: String ->
      // Do not cancel between native open and registering ownership: destruction must
      // either see this handle or close it when the blocking native call completes.
      val result = withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        val value = try {
          JSONObject(Mobile.open(address, remotePort.toLong(), identity))
        } catch (error: Exception) {
          // Only fixed Go diagnostic codes are safe; native errors can contain capabilities.
          val diagnostic = Regex("tailcat open failed: (peer_registration|service_dial)/(dns_failed|tls_certificate_failed|tls_failed|network_unreachable|connection_refused|network_timeout|deadline_exceeded|canceled|transport_failed)")
            .find(error.message.orEmpty())?.value ?: "tailcat open failed: native_exception"
          Log.w("T3Tailcat", diagnostic)
          throw error
        }
        val handle = value.getString("handle")
        val disposed = synchronized(lock) {
          if (destroyed || !BackgroundConnectionManager.connectionsAllowed) true else { handles.add(handle); false }
        }
        if (disposed) {
          Mobile.close(handle)
          throw IllegalStateException("Tailcat module is closed")
        }
        mapOf("handle" to handle, "httpBaseUrl" to value.getString("httpBaseUrl"))
      }
      result
    }

    AsyncFunction("close").Coroutine { handle: String ->
      withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        try {
          Mobile.close(handle)
        } finally {
          val removed = synchronized(lock) { handles.remove(handle) }
          if (removed) runCatching { sendEvent("onHandlesClosed", mapOf("handles" to listOf(handle))) }
        }
        Unit
      }
    }

    AsyncFunction("path").Coroutine { handle: String ->
      withContext(Dispatchers.IO) {
        val value = JSONObject(Mobile.path(handle))
        val result = mutableMapOf<String, Any>("kind" to value.getString("kind"))
        if (value.has("latencyMs")) result["latencyMs"] = value.getDouble("latencyMs")
        result
      }
    }

    OnDestroy {
      synchronized(lock) { destroyed = true }
      val active = drainHandles()
      val react = boundReactContext
      boundReactContext = null
      UiThreadUtil.runOnUiThread {
        removeBackgroundObserver?.invoke()
        removeBackgroundObserver = null
        BackgroundConnectionManager.closeHandles(active)
        BackgroundConnectionManager.detachReact(react)
      }
    }
  }
}

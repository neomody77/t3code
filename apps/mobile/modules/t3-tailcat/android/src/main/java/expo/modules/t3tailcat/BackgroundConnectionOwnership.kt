package expo.modules.t3tailcat

// Service and task ownership are separate: cleanup can outlive its service instance.
internal class BackgroundConnectionOwnership {
  private var serviceOwner: Any? = null
  private var taskOwner: Any? = null
  @Volatile var running = false
    private set
  var taskToken: String? = null
    private set

  fun serviceStarted(owner: Any) { serviceOwner = owner; running = true }
  fun disable() { running = false }
  fun serviceStopped(owner: Any): Boolean {
    if (serviceOwner !== owner) return false
    serviceOwner = null
    running = false
    return true
  }
  fun taskStarted(owner: Any, token: String): Boolean {
    if (serviceOwner !== owner || !running) return false
    taskOwner = owner
    taskToken = token
    return true
  }
  fun taskFinished(owner: Any, token: String): Boolean {
    if (taskOwner !== owner || taskToken != token) return false
    taskOwner = null
    taskToken = null
    return true
  }
}

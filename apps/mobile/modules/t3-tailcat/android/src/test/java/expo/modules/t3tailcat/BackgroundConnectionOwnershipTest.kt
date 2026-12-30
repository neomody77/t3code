package expo.modules.t3tailcat

import org.junit.Assert.*
import org.junit.Test

class BackgroundConnectionOwnershipTest {
  @Test fun oldServiceDestructionCannotSuspendItsReplacement() {
    val state = BackgroundConnectionOwnership()
    val old = Any()
    val replacement = Any()
    state.serviceStarted(old)
    state.serviceStarted(replacement)
    assertFalse(state.serviceStopped(old))
    assertTrue(state.running)
    assertTrue(state.serviceStopped(replacement))
    assertFalse(state.running)
  }

  @Test fun oldCleanupCannotFinishTheNewTaskEvenInTheSameService() {
    val state = BackgroundConnectionOwnership()
    val service = Any()
    state.serviceStarted(service)
    assertTrue(state.taskStarted(service, "old-token"))
    assertTrue(state.taskStarted(service, "new-token"))
    assertFalse(state.taskFinished(service, "old-token"))
    assertEquals("new-token", state.taskToken)
    assertTrue(state.taskFinished(service, "new-token"))
    assertNull(state.taskToken)
    assertFalse(state.taskFinished(service, "new-token"))
    assertTrue(state.running)
  }

  @Test fun notificationStopPublishesStoppedBeforeCleanupFinishesTheOwnedTask() {
    val state = BackgroundConnectionOwnership()
    val service = Any()
    state.serviceStarted(service)
    state.taskStarted(service, "cleanup-token")
    state.disable()
    assertFalse(state.running)
    assertEquals("cleanup-token", state.taskToken)
    assertTrue(state.serviceStopped(service))
    assertEquals("cleanup-token", state.taskToken)
    assertTrue(state.taskFinished(service, "cleanup-token"))
    assertNull(state.taskToken)
  }

  @Test fun inactiveOrUnownedServiceCannotStartAnotherHeadlessTask() {
    val state = BackgroundConnectionOwnership()
    val service = Any()
    assertFalse(state.taskStarted(service, "no-service"))
    state.serviceStarted(service)
    assertFalse(state.taskStarted(Any(), "wrong-service"))
    state.disable()
    assertFalse(state.taskStarted(service, "already-stopped"))
  }
}

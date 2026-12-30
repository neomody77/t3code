import ExpoModulesCore
import Foundation
import Tailcat

public final class T3TailcatModule: Module {
  private let lock = NSLock()
  private var handles = Set<String>()
  private var destroyed = false
  private let workQueue = DispatchQueue(label: "com.t3tools.tailcat", attributes: .concurrent)

  public func definition() -> ModuleDefinition {
    Name("T3Tailcat")

    AsyncFunction("createIdentity") { () throws -> String in
      var error: NSError?
      let identity = MobileCreateIdentity(&error)
      if let error { throw error }
      return identity
    }.runOnQueue(workQueue)

    AsyncFunction("open") { (address: String, remotePort: Int, identity: String) throws -> [String: Any] in
      var error: NSError?
      let encoded = MobileOpen(address, remotePort, identity, &error)
      if let error { throw error }
      let value = try self.decode(encoded)
      guard let handle = value["handle"] as? String else { throw self.bridgeError() }
      self.lock.lock()
      let disposed = self.destroyed
      if !disposed { self.handles.insert(handle) }
      self.lock.unlock()
      if disposed {
        var closeError: NSError?
        MobileClose(handle, &closeError)
        throw self.bridgeError()
      }
      return value
    }.runOnQueue(workQueue)

    AsyncFunction("close") { (handle: String) throws in
      var error: NSError?
      MobileClose(handle, &error)
      if let error { throw error }
      self.lock.lock()
      self.handles.remove(handle)
      self.lock.unlock()
    }.runOnQueue(workQueue)

    AsyncFunction("path") { (handle: String) throws -> [String: Any] in
      var error: NSError?
      let encoded = MobilePath(handle, &error)
      if let error { throw error }
      return try self.decode(encoded)
    }.runOnQueue(workQueue)

    OnDestroy {
      self.lock.lock()
      self.destroyed = true
      let active = self.handles
      self.handles.removeAll()
      self.lock.unlock()
      self.workQueue.async {
        for handle in active {
          var error: NSError?
          MobileClose(handle, &error)
        }
      }
    }
  }

  private func decode(_ encoded: String) throws -> [String: Any] {
    guard let data = encoded.data(using: .utf8),
      let value = try JSONSerialization.jsonObject(with: data) as? [String: Any]
    else { throw bridgeError() }
    return value
  }

  private func bridgeError() -> NSError {
    NSError(domain: "T3Tailcat", code: 1, userInfo: [NSLocalizedDescriptionKey: "Tailcat native bridge is unavailable."])
  }
}

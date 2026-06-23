import SwiftUI
import FirebaseCore
import ComposeApp

private let appGroupID = "group.com.markduenas.markdownviewer"
private let pendingURLKey = "pending_shared_url"
private let pendingContentKey = "pending_shared_content"
private let pendingFilenameKey = "pending_shared_filename"

class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {
        FirebaseApp.configure()
        return true
    }

    // Called when another app opens a file with "Open In", or when the Share
    // Extension opens markdownviewer://open to bring us to the foreground.
    func application(_ app: UIApplication, open url: URL,
                     options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        if url.scheme == "markdownviewer" {
            // Triggered by the Share Extension — content is already in App Groups,
            // applicationDidBecomeActive will deliver it.
            return true
        }
        if url.isFileURL {
            var fileContent: String?
            NSFileCoordinator().coordinate(readingItemAt: url, error: nil) { coordURL in
                fileContent = try? String(contentsOf: coordURL, encoding: .utf8)
            }
            if let content = fileContent {
                ContentBridge.shared.deliver(content: content, fileName: url.lastPathComponent)
            }
            return true
        }
        return false
    }

    // Fires when the app becomes active — covers both cold launch return and
    // returning from the share sheet while the app is already foregrounded.
    func applicationDidBecomeActive(_ application: UIApplication) {
        // Small delay so the share extension's UserDefaults.synchronize() has
        // time to flush to the shared App Groups container before we read it.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) {
            self.deliverPendingShared()
        }
    }

    private func deliverPendingShared() {
        guard let defaults = UserDefaults(suiteName: appGroupID) else { return }

        if let urlString = defaults.string(forKey: pendingURLKey) {
            defaults.removeObject(forKey: pendingURLKey)
            defaults.synchronize()
            ContentBridge.shared.deliver(content: urlString, fileName: urlString)
        } else if let content = defaults.string(forKey: pendingContentKey) {
            let filename = defaults.string(forKey: pendingFilenameKey) ?? "shared.md"
            defaults.removeObject(forKey: pendingContentKey)
            defaults.removeObject(forKey: pendingFilenameKey)
            defaults.synchronize()
            ContentBridge.shared.deliver(content: content, fileName: filename)
        }
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

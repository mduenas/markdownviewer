import SwiftUI
import FirebaseCore
import ComposeApp

private let appGroupID = "group.com.markduenas.markdownviewer"
private let pendingURLKey = "pending_shared_url"

class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {
        FirebaseApp.configure()
        return true
    }

    // Called when another app opens a file or URL with "Open In" / "Open with"
    func application(_ app: UIApplication, open url: URL,
                     options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        if url.isFileURL {
            do {
                // Coordinate read so sandboxed files from other apps are accessible
                var readError: NSError?
                var fileContent: String?
                NSFileCoordinator().coordinate(readingItemAt: url, error: &readError) { coordURL in
                    fileContent = try? String(contentsOf: coordURL, encoding: .utf8)
                }
                if let content = fileContent {
                    ContentBridge.shared.deliver(content: content, fileName: url.lastPathComponent)
                }
            }
            return true
        }
        return false
    }

    // Called on every foreground transition — check if the Share Extension left a pending URL
    func applicationWillEnterForeground(_ application: UIApplication) {
        deliverPendingSharedURL()
    }

    private func deliverPendingSharedURL() {
        guard let defaults = UserDefaults(suiteName: appGroupID),
              let urlString = defaults.string(forKey: pendingURLKey) else { return }
        defaults.removeObject(forKey: pendingURLKey)
        defaults.synchronize()
        ContentBridge.shared.deliver(content: urlString, fileName: urlString)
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

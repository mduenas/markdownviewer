import UIKit
import UniformTypeIdentifiers

private let appGroupID = "group.com.markduenas.markdownviewer"
private let pendingURLKey = "pending_shared_url"
private let pendingContentKey = "pending_shared_content"
private let pendingFilenameKey = "pending_shared_filename"

class ShareViewController: UIViewController {

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        extractAndSave()
    }

    private func extractAndSave() {
        guard let item = extensionContext?.inputItems.first as? NSExtensionItem,
              let attachments = item.attachments, !attachments.isEmpty else {
            finish()
            return
        }

        let markdownType = "net.daringfireball.markdown"
        let fileURLType  = UTType.fileURL.identifier
        let urlType      = UTType.url.identifier
        let textType     = UTType.plainText.identifier

        for provider in attachments where provider.hasItemConformingToTypeIdentifier(markdownType) {
            provider.loadItem(forTypeIdentifier: markdownType, options: nil) { [weak self] item, _ in
                self?.handleFileItem(item, fallbackName: "shared.md")
            }
            return
        }

        for provider in attachments where provider.hasItemConformingToTypeIdentifier(fileURLType) {
            provider.loadItem(forTypeIdentifier: fileURLType, options: nil) { [weak self] item, _ in
                self?.handleFileItem(item, fallbackName: "shared.md")
            }
            return
        }

        for provider in attachments where provider.hasItemConformingToTypeIdentifier(urlType) {
            provider.loadItem(forTypeIdentifier: urlType, options: nil) { [weak self] item, _ in
                if let url = item as? URL, !url.isFileURL {
                    self?.saveURL(url.absoluteString)
                } else if let str = item as? String, str.hasPrefix("http") {
                    self?.saveURL(str)
                }
                self?.finish()
            }
            return
        }

        for provider in attachments where provider.hasItemConformingToTypeIdentifier(textType) {
            provider.loadItem(forTypeIdentifier: textType, options: nil) { [weak self] item, _ in
                if let text = item as? String {
                    if text.hasPrefix("https://") || text.hasPrefix("http://") {
                        self?.saveURL(text)
                    } else {
                        self?.saveContent(text, filename: "shared.md")
                    }
                }
                self?.finish()
            }
            return
        }

        finish()
    }

    private func handleFileItem(_ item: Any?, fallbackName: String) {
        defer { finish() }
        var content: String?
        var filename = fallbackName

        if let url = item as? URL {
            filename = url.lastPathComponent.isEmpty ? fallbackName : url.lastPathComponent
            NSFileCoordinator().coordinate(readingItemAt: url, error: nil) { coordURL in
                content = try? String(contentsOf: coordURL, encoding: .utf8)
            }
        } else if let data = item as? Data {
            content = String(data: data, encoding: .utf8)
        } else if let text = item as? String {
            content = text
        }

        if let content = content {
            saveContent(content, filename: filename)
        }
    }

    private func saveURL(_ urlString: String) {
        guard let defaults = UserDefaults(suiteName: appGroupID) else { return }
        defaults.set(urlString, forKey: pendingURLKey)
        defaults.removeObject(forKey: pendingContentKey)
        defaults.removeObject(forKey: pendingFilenameKey)
        defaults.synchronize()
    }

    private func saveContent(_ content: String, filename: String) {
        guard let defaults = UserDefaults(suiteName: appGroupID) else { return }
        defaults.set(content, forKey: pendingContentKey)
        defaults.set(filename, forKey: pendingFilenameKey)
        defaults.removeObject(forKey: pendingURLKey)
        defaults.synchronize()
    }

    // Must run on main thread — extensionContext?.open() silently fails on background threads.
    private func finish() {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            guard let url = URL(string: "markdownviewer://open") else {
                self.extensionContext?.completeRequest(returningItems: [], completionHandler: nil)
                return
            }
            self.extensionContext?.open(url) { success in
                if !success {
                    // open() not supported on this iOS version — complete normally.
                    // Content is in App Groups; it will be delivered when the user
                    // manually switches to Markdown Mermaid.
                    self.extensionContext?.completeRequest(returningItems: [], completionHandler: nil)
                }
            }
        }
    }
}

import UIKit
import Social
import MobileCoreServices
import UniformTypeIdentifiers

private let appGroupID = "group.com.markduenas.markdownviewer"
private let pendingURLKey = "pending_shared_url"

class ShareViewController: UIViewController {

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        extractAndSave()
    }

    private func extractAndSave() {
        guard let item = extensionContext?.inputItems.first as? NSExtensionItem,
              let attachments = item.attachments else {
            finish()
            return
        }

        // Try URL first, then plain text
        let urlType = UTType.url.identifier
        let textType = UTType.plainText.identifier

        for provider in attachments {
            if provider.hasItemConformingToTypeIdentifier(urlType) {
                provider.loadItem(forTypeIdentifier: urlType, options: nil) { [weak self] item, _ in
                    let urlString: String?
                    if let url = item as? URL {
                        urlString = url.absoluteString
                    } else if let str = item as? String {
                        urlString = str
                    } else {
                        urlString = nil
                    }
                    if let urlString = urlString {
                        self?.save(urlString: urlString)
                    }
                    self?.finish()
                }
                return
            } else if provider.hasItemConformingToTypeIdentifier(textType) {
                provider.loadItem(forTypeIdentifier: textType, options: nil) { [weak self] item, _ in
                    if let text = item as? String,
                       text.hasPrefix("https://") || text.hasPrefix("http://") {
                        self?.save(urlString: text)
                    }
                    self?.finish()
                }
                return
            }
        }

        finish()
    }

    private func save(urlString: String) {
        let defaults = UserDefaults(suiteName: appGroupID)
        defaults?.set(urlString, forKey: pendingURLKey)
        defaults?.synchronize()
    }

    private func finish() {
        extensionContext?.completeRequest(returningItems: [], completionHandler: nil)
    }
}

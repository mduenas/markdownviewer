import UIKit
import UniformTypeIdentifiers

private let appGroupID = "group.com.markduenas.markdownviewer"
private let pendingURLKey = "pending_shared_url"
private let pendingContentKey = "pending_shared_content"
private let pendingFilenameKey = "pending_shared_filename"

class ShareViewController: UIViewController {

    // MARK: - UI

    private let cardView = UIView()
    private let iconView = UIImageView()
    private let titleLabel = UILabel()
    private let subtitleLabel = UILabel()
    private let activityIndicator = UIActivityIndicatorView(style: .medium)

    override func viewDidLoad() {
        super.viewDidLoad()
        setupBackground()
        setupCard()
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        extractAndSave()
    }

    private func setupBackground() {
        view.backgroundColor = UIColor.black.withAlphaComponent(0.4)
        let tap = UITapGestureRecognizer(target: self, action: #selector(backgroundTapped))
        view.addGestureRecognizer(tap)
    }

    private func setupCard() {
        cardView.backgroundColor = UIColor.systemBackground
        cardView.layer.cornerRadius = 16
        cardView.layer.shadowColor = UIColor.black.cgColor
        cardView.layer.shadowOpacity = 0.15
        cardView.layer.shadowRadius = 12
        cardView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(cardView)

        let config = UIImage.SymbolConfiguration(pointSize: 36, weight: .medium)
        iconView.image = UIImage(systemName: "doc.text", withConfiguration: config)
        iconView.tintColor = UIColor.systemOrange
        iconView.contentMode = .scaleAspectFit
        iconView.translatesAutoresizingMaskIntoConstraints = false

        titleLabel.text = "Markdown Mermaid"
        titleLabel.font = UIFont.systemFont(ofSize: 17, weight: .semibold)
        titleLabel.textAlignment = .center
        titleLabel.translatesAutoresizingMaskIntoConstraints = false

        subtitleLabel.text = "Loading…"
        subtitleLabel.font = UIFont.systemFont(ofSize: 14)
        subtitleLabel.textColor = UIColor.secondaryLabel
        subtitleLabel.textAlignment = .center
        subtitleLabel.numberOfLines = 2
        subtitleLabel.translatesAutoresizingMaskIntoConstraints = false

        activityIndicator.startAnimating()
        activityIndicator.translatesAutoresizingMaskIntoConstraints = false

        let stack = UIStackView(arrangedSubviews: [iconView, titleLabel, subtitleLabel, activityIndicator])
        stack.axis = .vertical
        stack.spacing = 10
        stack.alignment = .center
        stack.translatesAutoresizingMaskIntoConstraints = false
        cardView.addSubview(stack)

        NSLayoutConstraint.activate([
            cardView.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            cardView.centerYAnchor.constraint(equalTo: view.centerYAnchor),
            cardView.widthAnchor.constraint(equalToConstant: 260),

            stack.topAnchor.constraint(equalTo: cardView.topAnchor, constant: 28),
            stack.bottomAnchor.constraint(equalTo: cardView.bottomAnchor, constant: -28),
            stack.leadingAnchor.constraint(equalTo: cardView.leadingAnchor, constant: 20),
            stack.trailingAnchor.constraint(equalTo: cardView.trailingAnchor, constant: -20),

            iconView.widthAnchor.constraint(equalToConstant: 48),
            iconView.heightAnchor.constraint(equalToConstant: 48),
        ])
    }

    private func showSuccess(_ message: String) {
        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.activityIndicator.stopAnimating()
            self.activityIndicator.isHidden = true

            let config = UIImage.SymbolConfiguration(pointSize: 36, weight: .medium)
            self.iconView.image = UIImage(systemName: "checkmark.circle.fill", withConfiguration: config)
            self.iconView.tintColor = UIColor.systemGreen
            self.subtitleLabel.text = message
        }
    }

    private func showError(_ message: String) {
        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.activityIndicator.stopAnimating()
            self.activityIndicator.isHidden = true

            let config = UIImage.SymbolConfiguration(pointSize: 36, weight: .medium)
            self.iconView.image = UIImage(systemName: "exclamationmark.triangle", withConfiguration: config)
            self.iconView.tintColor = UIColor.systemRed
            self.subtitleLabel.text = message
        }
    }

    @objc private func backgroundTapped() {
        finish()
    }

    // MARK: - Extraction

    private func extractAndSave() {
        guard let item = extensionContext?.inputItems.first as? NSExtensionItem,
              let attachments = item.attachments, !attachments.isEmpty else {
            showError("Nothing to share.")
            scheduleFinish(after: 1.5)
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
                guard let self else { return }
                var urlString: String?
                if let url = item as? URL, !url.isFileURL {
                    urlString = url.absoluteString
                } else if let str = item as? String, str.hasPrefix("http") {
                    urlString = str
                }
                if let urlString {
                    if self.saveURL(urlString) {
                        self.showSuccess("Ready! Switch to Markdown Mermaid to view.")
                    } else {
                        self.showError("App Groups not configured. Please reinstall.")
                    }
                } else {
                    self.showError("Couldn't read the shared item.")
                }
                self.scheduleFinish(after: 2.0)
            }
            return
        }

        for provider in attachments where provider.hasItemConformingToTypeIdentifier(textType) {
            provider.loadItem(forTypeIdentifier: textType, options: nil) { [weak self] item, _ in
                guard let self else { return }
                if let text = item as? String {
                    let saved: Bool
                    if text.hasPrefix("https://") || text.hasPrefix("http://") {
                        saved = self.saveURL(text)
                    } else {
                        saved = self.saveContent(text, filename: "shared.md")
                    }
                    if saved {
                        self.showSuccess("Ready! Switch to Markdown Mermaid to view.")
                    } else {
                        self.showError("App Groups not configured. Please reinstall.")
                    }
                } else {
                    self.showError("Couldn't read the shared item.")
                }
                self.scheduleFinish(after: 2.0)
            }
            return
        }

        showError("This file type isn't supported.")
        scheduleFinish(after: 2.0)
    }

    private func handleFileItem(_ item: Any?, fallbackName: String) {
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

        if let content {
            if saveContent(content, filename: filename) {
                showSuccess("Ready! Switch to Markdown Mermaid to view.")
            } else {
                showError("App Groups not configured. Please reinstall.")
            }
        } else {
            showError("Couldn't read the file.")
        }
        scheduleFinish(after: 2.0)
    }

    // MARK: - Persistence

    @discardableResult
    private func saveURL(_ urlString: String) -> Bool {
        guard let defaults = UserDefaults(suiteName: appGroupID) else { return false }
        defaults.set(urlString, forKey: pendingURLKey)
        defaults.removeObject(forKey: pendingContentKey)
        defaults.removeObject(forKey: pendingFilenameKey)
        defaults.synchronize()
        return true
    }

    @discardableResult
    private func saveContent(_ content: String, filename: String) -> Bool {
        guard let defaults = UserDefaults(suiteName: appGroupID) else { return false }
        defaults.set(content, forKey: pendingContentKey)
        defaults.set(filename, forKey: pendingFilenameKey)
        defaults.removeObject(forKey: pendingURLKey)
        defaults.synchronize()
        return true
    }

    // MARK: - Dismiss

    private func scheduleFinish(after delay: TimeInterval) {
        DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
            self?.finish()
        }
    }

    private func finish() {
        extensionContext?.completeRequest(returningItems: [], completionHandler: nil)
    }
}

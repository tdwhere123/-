import ActivityKit
import AppIntents
import Foundation

struct SitActivity: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        var label: String
        var start: Date?
        var end: Date?
        var frozenSeconds: Int
        var canResume: Bool
    }
    let sitID: UUID
}

// LiveActivityIntent runs in the containing app's process (not the widget process).
// Both targets describe the same intent; only the app target owns the timer store.
struct ToggleSitIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "暂停或继续静坐"
    static var openAppWhenRun: Bool = false
    @Parameter(title: "静坐标识") var sitID: String
    @Parameter(title: "继续") var shouldResume: Bool
    init() {}
    init(sitID: UUID, shouldResume: Bool) {
        self.sitID = sitID.uuidString
        self.shouldResume = shouldResume
    }
    @MainActor func perform() async throws -> some IntentResult {
        #if !ZEN_WIDGET
        if let id = UUID(uuidString: sitID) { await SitStore.shared.toggle(id: id, shouldResume: shouldResume) }
        #endif
        return .result()
    }
}

struct FinishSitIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "结束静坐"
    static var openAppWhenRun: Bool = false
    @Parameter(title: "静坐标识") var sitID: String
    init() {}
    init(sitID: UUID) { self.sitID = sitID.uuidString }
    @MainActor func perform() async throws -> some IntentResult {
        #if !ZEN_WIDGET
        if let id = UUID(uuidString: sitID) { await SitStore.shared.finish(id: id) }
        #endif
        return .result()
    }
}

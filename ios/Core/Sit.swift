import Foundation

enum SitMode: String, Codable, CaseIterable { case countdown, stopwatch }
enum Bell: String, Codable, CaseIterable {
    case wood, chime, custom, none
    var label: String {
        switch self { case .wood: return "木鱼"; case .chime: return "引磬"; case .custom: return "自定义法器"; case .none: return "无声" }
    }
}

struct SitSettings: Codable {
    var mode = SitMode.countdown
    var minutes = 25
    var prep = 10
    var interval = 0
    var opening = Bell.wood
    var closing = Bell.chime
    var ambient: String?
    var ambientName: String?
    var customBell: String?
    var customBellName: String?
    var loop = true
    var breathing = true

    var target: TimeInterval? { mode == .countdown ? Double(minutes) * 60 : nil }
}

struct Sit: Codable, Identifiable {
    let id: UUID
    let settings: SitSettings
    private(set) var segmentStart: Date?
    private(set) var accumulated: TimeInterval = 0

    init(settings: SitSettings, now: Date, id: UUID = UUID()) {
        self.id = id
        self.settings = settings
        segmentStart = now
    }

    var paused: Bool { segmentStart == nil }
    var prep: TimeInterval { Double(settings.prep) }
    func total(_ now: Date) -> TimeInterval {
        accumulated + (segmentStart.map { max(0, now.timeIntervalSince($0)) } ?? 0)
    }
    func sitting(_ now: Date) -> TimeInterval {
        let value = max(0, total(now) - prep)
        return min(value, settings.target ?? value)
    }
    func remaining(_ now: Date) -> TimeInterval? {
        let elapsed = total(now)
        if elapsed < prep { return prep - elapsed }
        return settings.target.map { max(0, prep + $0 - elapsed) }
    }
    func due(_ now: Date) -> Bool {
        settings.target.map { total(now) >= prep + $0 } ?? false
    }
    var end: Date? {
        guard let segmentStart, let target = settings.target else { return nil }
        return segmentStart.addingTimeInterval(prep + target - accumulated)
    }
    mutating func pause(_ now: Date) { accumulated = total(now); segmentStart = nil }
    mutating func resume(_ now: Date) { if paused { segmentStart = now } }

    enum Cue: String, Codable { case opening, interval, end }
    struct Signal: Identifiable, Equatable {
        let id: String
        let at: Date
        let cue: Cue
        let bell: Bell
    }

    // Hold the ending slot, then spend at most 60 pending requests on opening/interval cues.
    // Replenished on return to the app and while a selected audio track keeps the app running.
    func upcoming(after now: Date, limit: Int = 60) -> [Signal] {
        guard let start = segmentStart, limit > 0 else { return [] }
        let zero = start.addingTimeInterval(prep - accumulated)
        var result: [Signal] = []
        func signal(_ cue: Cue, _ bell: Bell, _ at: Date, _ suffix: String) -> Signal {
            Signal(id: "\(id.uuidString).\(suffix)", at: at, cue: cue, bell: bell)
        }
        if let end, end > now { result.append(signal(.end, settings.closing, end, "end")) }
        if zero > now, result.count < limit, settings.opening != .none {
            result.append(signal(.opening, settings.opening, zero, "opening"))
        }
        let step = Double(settings.interval) * 60
        guard step > 0, settings.closing != .none else { return result.sorted { $0.at < $1.at } }
        var index = max(1, Int(max(0, now.timeIntervalSince(zero)) / step) + 1)
        while result.count < limit {
            let date = zero.addingTimeInterval(step * Double(index))
            if let end, end.timeIntervalSince(date) < 8 { break }
            result.append(signal(.interval, settings.closing, date, "interval.\(index)"))
            index += 1
        }
        return result.sorted { $0.at < $1.at }
    }
}

struct SitRecord: Codable, Identifiable {
    let id: UUID
    let completedAt: Date
    let seconds: Int
    var note: String = ""
}

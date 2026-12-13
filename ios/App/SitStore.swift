import AVFoundation
import ActivityKit
import Foundation
import Observation
import UIKit
import UserNotifications

@MainActor @Observable final class SitStore {
    static let shared = SitStore()

    private struct Disk: Codable {
        var settings = SitSettings()
        var sit: Sit?
        var draft: SitRecord?
        var records: [SitRecord] = []
    }
    private var disk: Disk
    private let root: URL
    private let stateFile: URL
    private let audioDir: URL
    private let audio: SitAudio
    private let notifications = UNUserNotificationCenter.current()
    private var effectTask: Task<Void, Never>?
    private var tickTask: Task<Void, Never>?
    private var refreshAt = Date.distantPast
    private var fallbackAfter = Date.distantPast
    private var booted = false
    private var active = false
    private var didRequestNotifications = false
    private(set) var notificationsAvailable = false
    private(set) var liveAvailable = true
    var notice: String?
    var now = Date()
    var settings: SitSettings {
        get { disk.settings }
        set { var next = disk; next.settings = newValue; write(next) }
    }
    var sit: Sit? { disk.sit }
    var draft: SitRecord? { disk.draft }
    var records: [SitRecord] { disk.records }

    private init() {
        root = URL.applicationSupportDirectory.appending(path: "ZenTimer", directoryHint: .isDirectory)
        stateFile = root.appending(path: "state.json")
        audioDir = root.appending(path: "Audio", directoryHint: .isDirectory)
        audio = SitAudio(files: audioDir)
        try? FileManager.default.createDirectory(at: audioDir, withIntermediateDirectories: true)
        if let input = try? Data(contentsOf: stateFile),
           let decoded = try? JSONDecoder().decode(Disk.self, from: input) { disk = decoded }
        else {
            disk = Disk()
            if FileManager.default.fileExists(atPath: stateFile.path) {
                notice = "无法读取修习数据。原文件已保留；请解锁后重新打开。"
                storageBlocked = true
            }
        }
    }

    private var storageBlocked = false

    @discardableResult private func write(_ next: Disk) -> Bool {
        guard !storageBlocked else {
            notice = "修习数据暂不可读取，未覆盖原记录。"
            return false
        }
        do {
            try JSONEncoder().encode(next).write(to: stateFile, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
            disk = next
            return true
        } catch { notice = "无法保存修习数据，请检查设备存储。"; return false }
    }

    func foreground(_ value: Bool) {
        active = value
        guard value else { return }
        liveAvailable = ActivityAuthorizationInfo().areActivitiesEnabled
        if !booted { booted = true; fallbackAfter = Date() }
        tick()
        sync()
        startTicker()
    }

    func start() async {
        guard disk.sit == nil && disk.draft == nil else { return }
        if !didRequestNotifications {
            didRequestNotifications = true
            let permission = await notifications.notificationSettings()
            if permission.authorizationStatus == .notDetermined {
                _ = try? await notifications.requestAuthorization(options: [.alert, .sound])
            }
        }
        guard disk.sit == nil && disk.draft == nil else { return }
        await updatePermission()
        guard disk.sit == nil && disk.draft == nil else { return }
        let date = Date()
        let s = Sit(settings: settings, now: date)
        var next = disk; next.sit = s
        guard write(next) else { return }
        now = date; fallbackAfter = date
        if !audio.start(s.settings.ambient, loop: s.settings.loop, offset: 0) {
            notice = "背景音没能播放，计时仍在继续。"
        }
        if s.prep == 0 { audio.playBell(s.settings.opening, custom: s.settings.customBell) }
        sync(); startTicker()
    }

    func toggle(id: UUID, shouldResume: Bool) async {
        tick()
        guard var s = sit, s.id == id, s.paused == shouldResume else { return }
        let date = Date()
        if shouldResume { s.resume(date) } else { s.pause(date) }
        var next = disk; next.sit = s
        guard write(next) else { return }
        now = date; fallbackAfter = date
        if shouldResume {
            if !audio.start(s.settings.ambient, loop: s.settings.loop, offset: s.total(date)) {
                notice = "背景音没能继续，计时仍在继续。"
            }
        } else { audio.stop() }
        sync(); startTicker()
        await effectTask?.value
    }

    func finish(id: UUID, discard: Bool = false) async {
        guard sit?.id == id else { return }
        settle(at: Date(), discard: discard, early: true)
        await effectTask?.value
    }

    private func settle(at date: Date, discard: Bool, early: Bool) {
        guard let s = sit else { return }
        let seconds = Int(s.sitting(date))
        var next = disk
        next.sit = nil
        if !discard && seconds >= (early && !s.due(date) ? 5 : 1) {
            next.draft = SitRecord(id: s.id, completedAt: s.due(date) ? s.end ?? date : date, seconds: seconds)
        }
        guard write(next) else { return }
        audio.stop()
        if !discard && next.draft != nil && early && !s.due(date) {
            audio.playBell(s.settings.closing, custom: s.settings.customBell)
        }
        // Don't cancel an end cue at the deadline before the OS has had a chance to deliver it.
        sync(preserveDueEnd: !discard && s.due(date) ? s.id : nil)
    }

    func resolveDraft(note: String?) {
        guard var d = draft else { return }
        var next = disk
        if let note {
            d.note = note.trimmingCharacters(in: .whitespacesAndNewlines)
            if !next.records.contains(where: { $0.id == d.id }) { next.records.insert(d, at: 0) }
        }
        next.draft = nil
        write(next)
    }

    func deleteRecord(_ id: UUID) {
        var next = disk; next.records.removeAll { $0.id == id }; write(next)
    }

    func importAudio(_ url: URL) {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        let ext = String(url.pathExtension.lowercased().prefix(10))
        let name = UUID().uuidString + (ext.isEmpty ? "" : "." + ext)
        let dest = audioDir.appending(path: name)
        do {
            let size = try url.resourceValues(forKeys: [.fileSizeKey, .isRegularFileKey])
            guard size.isRegularFile == true, let bytes = size.fileSize, bytes <= 100_000_000 else {
                notice = "请选择不超过 100 MB 的音频文件。"; return
            }
            try FileManager.default.copyItem(at: url, to: dest)
            guard try AVAudioPlayer(contentsOf: dest).duration > 0 else {
                try? FileManager.default.removeItem(at: dest); notice = "该音频无法播放。"; return
            }
            var next = disk
            let old = next.settings.ambient
            next.settings.ambient = name
            next.settings.ambientName = url.deletingPathExtension().lastPathComponent
            if write(next) {
                if let old { try? FileManager.default.removeItem(at: audioDir.appending(path: old)) }
            } else { try? FileManager.default.removeItem(at: dest) }
        } catch {
            try? FileManager.default.removeItem(at: dest)
            notice = "无法导入这段音频。"
        }
    }
    func importBell(_ url: URL) {
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        let filename = "zen-bell-" + UUID().uuidString + ".wav"
        do {
            try audio.importBell(from: url, name: filename)
            var next = disk
            let old = next.settings.customBell
            next.settings.customBell = filename
            next.settings.customBellName = url.deletingPathExtension().lastPathComponent
            if write(next) {
                if let old { audio.removeBell(old) }
            } else { audio.removeBell(filename) }
        } catch {
            audio.removeBell(filename)
            notice = "法器音频须短于 30 秒，并为可读取的单声道或双声道文件。"
        }
    }

    func removeBell() {
        var next = disk
        guard let old = next.settings.customBell else { return }
        next.settings.customBell = nil; next.settings.customBellName = nil
        if next.settings.opening == .custom { next.settings.opening = .wood }
        if next.settings.closing == .custom { next.settings.closing = .chime }
        if write(next) { audio.removeBell(old) }
    }

    func removeAudio() {
        let old = settings.ambient
        var next = disk; next.settings.ambient = nil; next.settings.ambientName = nil
        if write(next), let old { try? FileManager.default.removeItem(at: audioDir.appending(path: old)) }
    }

    func audioInterrupted() {
        audio.stop()
        if sit?.settings.ambient != nil { notice = "背景音已中断，计时继续。" }
    }
    func restoreAudio() {
        guard let s = sit, !s.paused else { return }
        _ = audio.start(s.settings.ambient, loop: s.settings.loop, offset: s.total(Date()))
    }

    private func startTicker() {
        guard sit != nil && tickTask == nil else { return }
        tickTask = Task { [weak self] in
            while let self, self.sit != nil, !Task.isCancelled {
                self.tick()
                try? await Task.sleep(for: .milliseconds(250))
            }
            self?.tickTask = nil
        }
    }
    private func tick() {
        let date = Date(); now = date
        guard let s = sit, !s.paused else { fallbackAfter = date; return }
        // Foreground fallback when notification sound is not available; do not replay cues missed during suspension.
        if active && !notificationsAvailable && date.timeIntervalSince(fallbackAfter) < 2 {
            if let cue = s.upcoming(after: fallbackAfter).last(where: { $0.at <= date }) {
                audio.playBell(cue.bell, custom: s.settings.customBell)
            }
        }
        fallbackAfter = date
        if s.due(date) { settle(at: date, discard: false, early: false); return }
        if date.timeIntervalSince(refreshAt) > 15 * 60 { sync() }
    }

    private func updatePermission() async {
        let p = await notifications.notificationSettings()
        notificationsAvailable = p.authorizationStatus == .authorized &&
            p.soundSetting == .enabled
    }

    private func sync(preserveDueEnd: UUID? = nil) {
        refreshAt = Date()
        let before = effectTask
        before?.cancel()
        effectTask = Task { [weak self] in
            // Serialize external effects so an older queued pause cannot overwrite a newer resume.
            await before?.value
            guard let self, !Task.isCancelled else { return }
            await self.reconcile(preserveDueEnd: preserveDueEnd)
        }
    }

    private func reconcile(preserveDueEnd: UUID?) async {
        await updatePermission()
        guard !Task.isCancelled else { return }
        let current = sit
        let desired = current?.upcoming(after: Date()) ?? []
        let desiredIDs = Set(desired.map { "zen." + $0.id })
        let justCompleted = draft.flatMap { Date().timeIntervalSince($0.completedAt) < 4 ? $0.id : nil }
        let keepEnd = (preserveDueEnd ?? justCompleted).map { "zen." + $0.uuidString + ".end" }
        let pending = await notifications.pendingNotificationRequests()
        guard !Task.isCancelled else { return }
        let oldIDs = Set(pending.map(\.identifier))
        let obsolete = oldIDs.filter { $0.hasPrefix("zen.") && !desiredIDs.contains($0) && $0 != keepEnd }
        notifications.removePendingNotificationRequests(withIdentifiers: Array(obsolete))
        let oldDates = Dictionary(uniqueKeysWithValues: pending.map {
            ($0.identifier, ($0.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate())
        })
        // Schedule the final cue first so an immediate lock does not leave it behind a long batch.
        for cue in desired.filter({ $0.cue == .end }) + desired.filter({ $0.cue != .end }) {
            guard !Task.isCancelled else { return }
            let key = "zen." + cue.id
            // Resume can reuse an ID at a different time. Adding the same ID replaces its old timestamp.
            if let previous = oldDates[key] ?? nil, abs(previous.timeIntervalSince(cue.at)) < 1 { continue }
            guard cue.at.timeIntervalSinceNow >= 0.25 else { continue }
            let content = UNMutableNotificationContent()
            content.title = "禅修计时"
            switch cue.cue {
            case .opening: content.body = "调息结束，开始静坐"
            case .interval: content.body = "静坐阶段报时"
            case .end: content.body = "静坐结束"; content.threadIdentifier = "zen-sit"
            }
            if let sound = audio.notificationName(cue.bell, custom: current?.settings.customBell) {
                content.sound = UNNotificationSound(named: UNNotificationSoundName(rawValue: sound))
            }
            var calendar = Calendar(identifier: .gregorian); calendar.timeZone = TimeZone(secondsFromGMT: 0)!
            var date = calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: cue.at.roundedUpToSecond)
            date.timeZone = calendar.timeZone
            do {
                try await notifications.add(UNNotificationRequest(identifier: key, content: content,
                    trigger: UNCalendarNotificationTrigger(dateMatching: date, repeats: false)))
            } catch {
                if notificationsAvailable { notice = "部分系统提醒未能安排，请检查通知设置。" }
            }
        }
        guard !Task.isCancelled else { return }
        await updateActivity(current)
    }

    private func updateActivity(_ sit: Sit?) async {
        let activities = Activity<SitActivity>.activities
        for item in activities where item.attributes.sitID != sit?.id {
            await item.end(nil, dismissalPolicy: .immediate)
        }
        guard !Task.isCancelled, let sit else { return }
        liveAvailable = ActivityAuthorizationInfo().areActivitiesEnabled
        guard liveAvailable else { return }
        let date = Date()
        // A countdown includes preparation on the lock screen. The opening sound marks the phase transition
        // independently of whether iOS keeps the process awake.
        let stopwatchStart = sit.segmentStart.map { $0.addingTimeInterval(-sit.accumulated) }
        let seconds = sit.settings.target.map { max(0, sit.prep + $0 - sit.total(date)) } ?? sit.total(date)
        let state = SitActivity.ContentState(
            label: sit.paused ? "已暂停" : "静坐计时",
            start: sit.paused ? nil : (sit.end == nil ? stopwatchStart : date),
            end: sit.end, frozenSeconds: Int(seconds.rounded(.up)), canResume: sit.paused
        )
        let content = ActivityContent(state: state, staleDate: sit.end)
        if let activity = activities.first(where: { $0.attributes.sitID == sit.id }) {
            await activity.update(content)
        } else if active {
            do { _ = try Activity.request(attributes: SitActivity(sitID: sit.id), content: content, pushType: nil) }
            catch { liveAvailable = false; notice = "锁屏实时活动未能开启，系统法器提醒仍可单独使用。" }
        }
    }
}

private extension Date {
    var roundedUpToSecond: Date { Date(timeIntervalSince1970: ceil(timeIntervalSince1970)) }
}

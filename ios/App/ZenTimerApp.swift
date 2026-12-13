import AVFoundation
import SwiftUI
import UIKit
import UniformTypeIdentifiers
import UserNotifications

final class ZenAppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter,
                                willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        notification.request.identifier.hasPrefix("zen.") ? [.sound] : []
    }
}

@main struct ZenTimerApp: App {
    @UIApplicationDelegateAdaptor(ZenAppDelegate.self) private var delegate
    @Environment(\.scenePhase) private var phase
    @State private var store = SitStore.shared
    @State private var tab = 0

    var body: some Scene {
        WindowGroup {
            TabView(selection: $tab) {
                SitScreen(store: store).tabItem { Label("静坐", systemImage: "leaf") }.tag(0)
                JournalScreen(store: store).tabItem { Label("记录", systemImage: "book.closed") }.tag(1)
            }
            .tint(Color(red: 0.28, green: 0.43, blue: 0.34))
            .onChange(of: phase, initial: true) { _, newValue in store.foreground(newValue == .active) }
            .onOpenURL { url in if url.scheme == "yinian" && url.host == "sit" { tab = 0 } }
            .onReceive(NotificationCenter.default.publisher(for: AVAudioSession.interruptionNotification)) { notification in
                let raw = notification.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt
                guard let raw, let type = AVAudioSession.InterruptionType(rawValue: raw) else { return }
                if type == .began { store.audioInterrupted() }
                else if let options = notification.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt,
                        AVAudioSession.InterruptionOptions(rawValue: options).contains(.shouldResume) {
                    store.restoreAudio()
                }
            }
            .onReceive(NotificationCenter.default.publisher(for: AVAudioSession.routeChangeNotification)) { notification in
                if let reason = notification.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt,
                   AVAudioSession.RouteChangeReason(rawValue: reason) == .oldDeviceUnavailable {
                    store.audioInterrupted()
                }
            }
        }
    }
}

private struct SitScreen: View {
    @Bindable var store: SitStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var note = ""
    @State private var importing = false
    @State private var importingBell = false
    @State private var setup = false
    @State private var starting = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 26) {
                    Text("一 念").font(.system(size: 40, weight: .light, design: .serif))
                    if let d = store.draft { completed(d) }
                    else if let s = store.sit { running(s) }
                    else { ready }
                    if let notice = store.notice {
                        Text(notice).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .frame(maxWidth: 440)
                .padding(24)
                .frame(maxWidth: .infinity)
            }
            .background { LinearGradient(colors: [Color.primary.opacity(0.035), .clear],
                                         startPoint: .topLeading, endPoint: .bottomTrailing).ignoresSafeArea() }
            .navigationTitle("静坐").navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if store.sit == nil && store.draft == nil {
                    Button { setup = true } label: { Label("法器与音频", systemImage: "slider.horizontal.3") }
                }
            }
            .sheet(isPresented: $setup) { controls }
        }
    }

    private var ready: some View {
        VStack(spacing: 20) {
            Text("入座，照看这一念。").foregroundStyle(.secondary)
            Picker("计时模式", selection: $store.settings.mode) {
                Text("倒计时").tag(SitMode.countdown)
                Text("自由正计时").tag(SitMode.stopwatch)
            }.pickerStyle(.segmented)
            Text(store.settings.mode == .countdown ? "\(store.settings.minutes) 分钟" : "不限时")
                .font(.system(size: 46, weight: .light, design: .serif))
                .accessibilityAddTraits(.isHeader)
            if store.settings.mode == .countdown {
                Stepper("静坐时长", value: $store.settings.minutes, in: 1...180)
            }
            Button {
                starting = true
                Task { await store.start(); starting = false }
            } label: {
                Text(starting ? "正在准备…" : "开始静坐").frame(maxWidth: .infinity).padding(.vertical, 8)
            }.buttonStyle(.borderedProminent).disabled(starting)
        }
    }

    private func running(_ s: Sit) -> some View {
        let prep = s.total(store.now) < s.prep
        return VStack(spacing: 22) {
            Text(s.paused ? "已暂停" : prep ? "调息入座" : "静坐中").foregroundStyle(.secondary)
            let breathing = s.settings.breathing && !s.paused && !reduceMotion
            let size = breathing ? 1 + 0.12 * sin(store.now.timeIntervalSinceReferenceDate * .pi / 5) : 1
            ZStack {
                Circle().fill(.mint.opacity(0.12)).frame(width: 184, height: 184)
                    .scaleEffect(size).accessibilityHidden(true)
                let value = s.remaining(store.now).map { $0.rounded(.up) } ?? s.sitting(store.now)
                Text(clock(Int(value))).font(.system(size: 48, weight: .light, design: .monospaced))
                    .accessibilityLabel("计时 \(clock(Int(value)))")
            }.frame(height: 225)
            HStack {
                Button(s.paused ? "继续" : "暂停") {
                    Task { await store.toggle(id: s.id, shouldResume: s.paused) }
                }.buttonStyle(.borderedProminent)
                Button("结束") { Task { await store.finish(id: s.id) } }.buttonStyle(.bordered)
            }
            Button("放弃本次", role: .destructive) { Task { await store.finish(id: s.id, discard: true) } }
                .font(.footnote)
            if !store.notificationsAvailable {
                Text("锁屏法器受系统通知权限、静音和专注模式影响。").font(.footnote).foregroundStyle(.secondary)
            }
            if !store.liveAvailable {
                Text("实时活动未开启；可在系统设置中检查。").font(.footnote).foregroundStyle(.secondary)
            }
        }
    }

    private func completed(_ d: SitRecord) -> some View {
        VStack(spacing: 16) {
            Text("静坐结束").font(.title2)
            Text(clock(d.seconds)).font(.largeTitle.monospacedDigit())
            TextField("修习随笔（可选）", text: $note, axis: .vertical)
                .lineLimit(3...7).textFieldStyle(.roundedBorder)
            HStack {
                Button("保存记录") { store.resolveDraft(note: note); if store.draft == nil { note = "" } }
                    .buttonStyle(.borderedProminent)
                Button("暂不记录") { store.resolveDraft(note: nil); if store.draft == nil { note = "" } }
            }
        }
    }

    private var controls: some View {
        NavigationStack {
            Form {
                Section("调息与法器") {
                    Stepper("入座调息：\(store.settings.prep) 秒", value: $store.settings.prep, in: 0...60, step: 5)
                    Stepper(store.settings.interval == 0 ? "关掉阶段报时" : "每 \(store.settings.interval) 分钟报时",
                            value: $store.settings.interval, in: 0...120)
                    Picker("开座", selection: $store.settings.opening) {
                        ForEach(Bell.allCases.filter { $0 != .custom || store.settings.customBell != nil }, id: \.self) { Text($0.label).tag($0) }
                    }
                    Picker("收座 / 阶段", selection: $store.settings.closing) {
                        ForEach(Bell.allCases.filter { $0 != .custom || store.settings.customBell != nil }, id: \.self) { Text($0.label).tag($0) }
                    }
                    Button("导入自定义法器") { importingBell = true; importing = true }
                    if let bell = store.settings.customBellName {
                        Text(bell).foregroundStyle(.secondary)
                        Button("移除自定义法器", role: .destructive) { store.removeBell() }
                    }
                    Toggle("呼吸微光", isOn: $store.settings.breathing)
                }
                Section("背景与引导音") {
                    Text(store.settings.ambientName ?? "无背景音").foregroundStyle(.secondary)
                    Button("从文件导入音频") { importingBell = false; importing = true }
                    if store.settings.ambient != nil {
                        Toggle("循环播放", isOn: $store.settings.loop)
                        Button("移除音频", role: .destructive) { store.removeAudio() }
                    }
                    Text("选中的音频从调息时开始播放；锁屏报时由系统通知负责。")
                        .font(.footnote).foregroundStyle(.secondary)
                }
                if let notice = store.notice { Text(notice).font(.footnote) }
            }.navigationTitle("法器与音频").navigationBarTitleDisplayMode(.inline)
             .toolbar { ToolbarItem(placement: .confirmationAction) { Button("完成") { setup = false } } }
             .fileImporter(isPresented: $importing, allowedContentTypes: [.audio]) {
                 switch $0 {
                 case .success(let url):
                     if importingBell { store.importBell(url) } else { store.importAudio(url) }
                 case .failure: store.notice = "没有读到音频文件。"
                 }
             }
        }
    }

    private func clock(_ n: Int) -> String {
        if n >= 3600 { return String(format: "%d:%02d:%02d", n / 3600, n / 60 % 60, n % 60) }
        return String(format: "%02d:%02d", n / 60, n % 60)
    }
}

private struct JournalScreen: View {
    var store: SitStore
    var body: some View {
        NavigationStack {
            Group {
                if store.records.isEmpty {
                    ContentUnavailableView("还没有静坐记录", systemImage: "book.closed", description: Text("每一座，都可以留一笔。"))
                } else {
                    List {
                        Section("累计 \(store.records.reduce(0) { $0 + $1.seconds } / 60) 分钟 · \(store.records.count) 座") {
                            ForEach(store.records) { record in
                                VStack(alignment: .leading, spacing: 5) {
                                    Text(record.completedAt.formatted(date: .abbreviated, time: .shortened))
                                    Text("\(record.seconds / 60) 分 \(record.seconds % 60) 秒").foregroundStyle(.secondary)
                                    if !record.note.isEmpty { Text(record.note).font(.callout) }
                                }.padding(.vertical, 4)
                            }.onDelete { offsets in
                                let ids = offsets.map { store.records[$0].id }
                                ids.forEach(store.deleteRecord)
                            }
                        }
                    }
                }
            }.navigationTitle("修习记录")
        }
    }
}

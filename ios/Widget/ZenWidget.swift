import Foundation
import ActivityKit
import SwiftUI
import WidgetKit

@main
struct ZenWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: SitActivity.self) { context in
            HStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("禅修计时 · " + (context.isStale ? "回到应用查看" : context.state.label))
                        .font(.caption)
                    if !context.isStale { clock(context.state).font(.title2) }
                }
                Spacer(minLength: 0)
                if !context.isStale { controls(context) }
            }
            .padding(16)
            .activityBackgroundTint(Color(red: 0.13, green: 0.20, blue: 0.17))
            .activitySystemActionForegroundColor(.white)
            .foregroundStyle(.white)
            .widgetURL(URL(string: "yinian://sit"))
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) { Image(systemName: "leaf") }
                DynamicIslandExpandedRegion(.trailing) {
                    if !context.isStale { clock(context.state) }
                }
                DynamicIslandExpandedRegion(.bottom) {
                    if context.isStale { Text("回到应用查看") }
                    else { HStack { Text(context.state.label); Spacer(); controls(context) } }
                }
            } compactLeading: {
                Image(systemName: "leaf")
            } compactTrailing: {
                if context.isStale { Image(systemName: "checkmark") }
                else { clock(context.state).frame(maxWidth: 58) }
            } minimal: {
                Image(systemName: "leaf")
            }
            .widgetURL(URL(string: "yinian://sit"))
        }
    }

    @ViewBuilder private func clock(_ state: SitActivity.ContentState) -> some View {
        if let start = state.start, let end = state.end, start < end {
            Text(timerInterval: start...end, countsDown: true).monospacedDigit()
        } else if let start = state.start {
            Text(start, style: .timer).monospacedDigit()
        } else {
            Text(String(format: "%02d:%02d", state.frozenSeconds / 60, state.frozenSeconds % 60)).monospacedDigit()
        }
    }

    private func controls(_ context: ActivityViewContext<SitActivity>) -> some View {
        HStack(spacing: 12) {
            Button(intent: ToggleSitIntent(sitID: context.attributes.sitID, shouldResume: context.state.canResume)) {
                Image(systemName: context.state.canResume ? "play.fill" : "pause.fill")
                    .frame(minWidth: 32, minHeight: 35)
            }.accessibilityLabel(context.state.canResume ? "继续" : "暂停")
            Button(intent: FinishSitIntent(sitID: context.attributes.sitID)) {
                Image(systemName: "stop.fill").frame(minWidth: 32, minHeight: 35)
            }.accessibilityLabel("结束")
        }.buttonStyle(.bordered)
    }
}

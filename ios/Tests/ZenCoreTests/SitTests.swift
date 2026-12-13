import XCTest
@testable import ZenCore

final class SitTests: XCTestCase {
    let t = Date(timeIntervalSince1970: 1_800_000_000)
    func testPausePrepAndResumePreservesRemaining() {
        var sit = Sit(settings: .init(), now: t)
        sit.pause(t.addingTimeInterval(3))
        XCTAssertEqual(sit.remaining(t.addingTimeInterval(300)), 7)
        XCTAssertTrue(sit.upcoming(after: t).isEmpty)
        sit.resume(t.addingTimeInterval(300))
        XCTAssertEqual(sit.end, t.addingTimeInterval(1807))
        XCTAssertEqual(sit.upcoming(after: t.addingTimeInterval(300)).first?.at, t.addingTimeInterval(307))
    }
    func testCountdownRestoresAfterDeadlineWithoutOvercount() throws {
        let sit = Sit(settings: .init(), now: t)
        let restored = try JSONDecoder().decode(Sit.self, from: JSONEncoder().encode(sit))
        XCTAssertTrue(restored.due(t.addingTimeInterval(9_000)))
        XCTAssertEqual(restored.sitting(t.addingTimeInterval(9_000)), 1_500)
    }
    func testCountdownReservesEndAndSkipsBellOverlap() {
        var options = SitSettings()
        options.minutes = 5
        options.interval = 1
        let signals = Sit(settings: options, now: t).upcoming(after: t)
        XCTAssertEqual(signals.map(\.cue), [.opening, .interval, .interval, .interval, .interval, .end])
        XCTAssertEqual(Sit(settings: options, now: t).upcoming(after: t, limit: 1).map(\.cue), [.end])
    }
    func testStopwatchRollsForwardWithoutInventingAnEnd() {
        var options = SitSettings()
        options.mode = .stopwatch
        options.interval = 1
        let sit = Sit(settings: options, now: t)
        let cues = sit.upcoming(after: t.addingTimeInterval(10_000))
        XCTAssertEqual(cues.count, 60)
        XCTAssertTrue(cues.allSatisfy { $0.cue == .interval })
        XCTAssertNil(sit.end)
        XCTAssertFalse(sit.due(t.addingTimeInterval(100_000)))
    }
    func testMuteKeepsSilentEndNotificationOnly() {
        var options = SitSettings()
        options.opening = .none
        options.closing = .none
        options.interval = 5
        let cues = Sit(settings: options, now: t).upcoming(after: t)
        XCTAssertEqual(cues.map(\.cue), [.end])
        XCTAssertEqual(cues.first?.bell, Bell.none)
    }
}

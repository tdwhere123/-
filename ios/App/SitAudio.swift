import AVFoundation
import Foundation

@MainActor final class SitAudio {
    private var ambient: AVAudioPlayer?
    private var strike: AVAudioPlayer?
    private var playingName: String?
    private let files: URL
    private let sounds: URL

    init(files: URL) {
        self.files = files
        sounds = URL.libraryDirectory.appending(path: "Sounds", directoryHint: .isDirectory)
        try? FileManager.default.createDirectory(at: sounds, withIntermediateDirectories: true)
        for bell in [Bell.wood, .chime] where !FileManager.default.fileExists(atPath: face(bell).path) {
            try? Self.wav(bell).write(to: face(bell), options: .atomic)
        }
    }

    func face(_ bell: Bell) -> URL { sounds.appending(path: "zen-\(bell.rawValue).wav") }
    func notificationName(_ bell: Bell, custom: String?) -> String? {
        let name = bell == .custom ? custom : (bell == .none ? nil : face(bell).lastPathComponent)
        guard let name, FileManager.default.fileExists(atPath: sounds.appending(path: name).path) else { return nil }
        return name
    }
    func importBell(from url: URL, name: String) throws {
        let source = try AVAudioFile(forReading: url)
        let format = source.processingFormat
        guard format.sampleRate >= 8_000, format.sampleRate <= 96_000,
              (1...2).contains(format.channelCount), source.length > 0,
              Double(source.length) / format.sampleRate < 30,
              let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(source.length)) else {
            throw CocoaError(.fileReadCorruptFile)
        }
        try source.read(into: buffer)
        let target = try AVAudioFile(forWriting: sounds.appending(path: name), settings: [
            AVFormatIDKey: kAudioFormatLinearPCM, AVSampleRateKey: format.sampleRate,
            AVNumberOfChannelsKey: format.channelCount, AVLinearPCMBitDepthKey: 16,
            AVLinearPCMIsFloatKey: false
        ], commonFormat: format.commonFormat, interleaved: format.isInterleaved)
        try target.write(from: buffer)
    }
    func removeBell(_ name: String) { try? FileManager.default.removeItem(at: sounds.appending(path: name)) }
    func playBell(_ bell: Bell, custom: String?) {
        guard let name = notificationName(bell, custom: custom) else { return }
        do {
            // An isolated bell must not create a silent background audio session.
            if ambient?.isPlaying != true {
                try AVAudioSession.sharedInstance().setCategory(.ambient)
            }
            strike = try AVAudioPlayer(contentsOf: sounds.appending(path: name))
            strike?.play()
        } catch { strike = nil }
    }
    func start(_ name: String?, loop: Bool, offset: TimeInterval) -> Bool {
        guard let name else { stop(); return true }
        do {
            let audio = AVAudioSession.sharedInstance()
            try audio.setCategory(.playback, mode: .default, options: .mixWithOthers)
            try audio.setActive(true)
            if playingName != name || ambient == nil {
                ambient = try AVAudioPlayer(contentsOf: files.appending(path: name))
                playingName = name
            }
            guard let ambient, ambient.duration > 0 else { stop(); return false }
            ambient.numberOfLoops = loop ? -1 : 0
            if loop { ambient.currentTime = offset.truncatingRemainder(dividingBy: ambient.duration) }
            else if offset >= ambient.duration { stop(); return true }
            else { ambient.currentTime = offset }
            let played = ambient.play()
            if !played { stop() }
            return played
        } catch { stop(); return false }
    }
    func stop() {
        let hadAudio = ambient != nil
        ambient?.stop()
        ambient = nil
        playingName = nil
        if hadAudio { try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation) }
    }

    private static func wav(_ bell: Bell) -> Data {
        let rate = 22_050
        let count = rate * (bell == .wood ? 3 : 4)
        var data = Data()
        func ascii(_ s: String) { data.append(contentsOf: s.utf8) }
        func int<T: FixedWidthInteger>(_ v: T) {
            var n = v.littleEndian
            withUnsafeBytes(of: &n) { data.append(contentsOf: $0) }
        }
        ascii("RIFF"); int(UInt32(36 + count * 2)); ascii("WAVEfmt "); int(UInt32(16))
        int(UInt16(1)); int(UInt16(1)); int(UInt32(rate)); int(UInt32(rate * 2))
        int(UInt16(2)); int(UInt16(16)); ascii("data"); int(UInt32(count * 2))
        for i in 0..<count {
            let t = Double(i) / Double(rate)
            var y = 0.0
            if bell == .wood {
                for offset in [0.0, 0.55, 1.10] where t >= offset {
                    let d = t - offset
                    y += min(1, d * 900) * exp(-d * 17) *
                        (sin(2 * .pi * 690 * d) * 0.49 + sin(2 * .pi * 1100 * d) * 0.11)
                }
            } else {
                let primary = sin(2 * .pi * 1200 * t) * exp(-t * 1.8) * 0.40
                let overtone = sin(2 * .pi * 1619 * t) * exp(-t * 3.5) * 0.16
                y = min(1, t * 600) * (primary + overtone)
            }
            int(Int16(max(-1, min(1, y)) * 27_000))
        }
        return data
    }
}

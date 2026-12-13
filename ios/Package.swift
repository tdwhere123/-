// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "ZenCore",
    products: [.library(name: "ZenCore", targets: ["ZenCore"])],
    targets: [
        .target(name: "ZenCore", path: "Core"),
        .testTarget(name: "ZenCoreTests", dependencies: ["ZenCore"])
    ]
)

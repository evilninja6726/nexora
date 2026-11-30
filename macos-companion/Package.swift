// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "NexoraCompanion",
    platforms: [
        .macOS(.v14)
    ],
    products: [
        .library(name: "NexoraCore", targets: ["NexoraCore"]),
        .executable(name: "NexoraCompanionApp", targets: ["NexoraCompanionApp"]),
    ],
    targets: [
        .target(
            name: "NexoraCore",
            path: "Sources/NexoraCore"
        ),
        .executableTarget(
            name: "NexoraCompanionApp",
            dependencies: ["NexoraCore"],
            path: "Sources/NexoraCompanionApp"
        ),
        .testTarget(
            name: "NexoraCoreTests",
            dependencies: ["NexoraCore"],
            path: "Tests/NexoraCoreTests"
        ),
    ]
)

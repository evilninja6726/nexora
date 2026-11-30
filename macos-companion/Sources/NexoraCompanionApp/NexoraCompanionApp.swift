import AppKit
import SwiftUI

@main
struct NexoraCompanionApp: App {
    @State private var viewModel = CompanionViewModel()

    init() {
        NSApplication.shared.setActivationPolicy(.regular)
    }

    var body: some Scene {
        WindowGroup("NEXORA Companion") {
            CompanionMainView(vm: viewModel)
                .frame(minWidth: 920, minHeight: 580)
        }
        .windowResizability(.contentMinSize)
    }
}

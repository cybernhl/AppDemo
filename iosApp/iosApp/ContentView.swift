import UIKit
import SwiftUI
// TODO(階段2): shared iOS target 開啟後產出 Shared framework，
// MainViewController() 無參數（org.connectbot.MainViewControllerKt）。
import Shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}

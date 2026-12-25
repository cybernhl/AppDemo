import UIKit
import SwiftUI
// Shared framework 由 connectcmpbot_rust :shared 產出（0.0.X），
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

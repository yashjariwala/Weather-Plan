//
//  ContentView.swift
//  WeatherPlan
//
//  Created by Yash Jariwala on 30/12/26.
//

import SwiftUI

struct ContentView: View {
    var body: some View {
        VStack {
            Image(systemName: "cloud.sun")
                .imageScale(.large)
                .foregroundStyle(.tint)
            Text("Weather Plan")
        }
        .padding()
    }
}

#Preview {
    ContentView()
}

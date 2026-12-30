# Third-party licenses

What Gjallarhorn Phone is built from, and which of its code uses it. The app itself is under the [GPL-3.0](LICENSE). These texts are also inside the APK, under `assets/licenses`.

| Part | License | Used by |
|---|---|---|
| [Jetpack Compose](https://developer.android.com/jetpack/androidx/releases/compose) with Material 3 | [Apache-2.0](modules/drawing/src/main/assets/licenses/Apache-2.0.txt) | `drawing` |
| [AndroidX Activity](https://developer.android.com/jetpack/androidx/releases/activity) | Apache-2.0 | `app` |
| [AndroidX Core](https://developer.android.com/jetpack/androidx/releases/core) | Apache-2.0 | `alerts`, `drawing`, `logbook`, `photos`, `updates` |
| Other [AndroidX](https://github.com/androidx/androidx) libraries, such as Lifecycle | Apache-2.0 | Come with the ones above |
| [Kotlin](https://github.com/JetBrains/kotlin) and its [coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | All code |
| [Kotlin serialization](https://github.com/Kotlin/kotlinx.serialization), [JetBrains annotations](https://github.com/JetBrains/java-annotations), [JSpecify](https://github.com/jspecify/jspecify), [Guava ListenableFuture](https://github.com/google/guava) | Apache-2.0 | Come with the ones above |
| [Bricolage Grotesque](https://github.com/ateliertriay/bricolage), a typeface | [OFL-1.1](modules/drawing/src/main/assets/licenses/BricolageGrotesque-OFL.txt) | `drawing` |
| [Hanken Grotesk](https://github.com/marcologous/hanken-grotesk), a typeface | [OFL-1.1](modules/drawing/src/main/assets/licenses/HankenGrotesk-OFL.txt) | `drawing` |

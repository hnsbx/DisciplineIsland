# Cloud build notes

- CI workflow: `.github/workflows/android-ci.yml`
- Build command in CI: `./gradlew --no-daemon --stacktrace :app:assembleDebug`
- JDK: 17 (Temurin)
- Gradle: 8.13
- Android SDK: platform 36, build-tools 36.0.0
- Android Gradle Plugin: 8.13.2
- Kotlin Android / Compose plugins: 2.2.20
- App target: SDK 35; min SDK 24

The current execution container has Java 21 but no Gradle executable, no Android SDK, no cached Android Gradle Plugin dependencies, and outbound DNS/network access is unavailable. Therefore a local `assembleDebug` cannot be run here. The GitHub Actions runner is intended to provide the required networked build environment once this project is pushed to a repository.

The GitHub connector account is authenticated, but the available connector actions do not include repository creation. An empty repository must be created through GitHub's web UI / ChatGPT Work browser, then the project can be pushed and the workflow run.

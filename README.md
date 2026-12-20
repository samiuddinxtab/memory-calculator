# Calculator

A focused Android calculator built with Kotlin and Jetpack Compose. It combines precise decimal arithmetic with a responsive Material 3 interface, an on-device calculation history, and practical display and formatting controls.

## Features

- **Precise arithmetic:** evaluates expressions with `BigDecimal`, standard operator precedence, parentheses, unary signs, and calculator-style percentage behavior.
- **Memory and repeat:** supports the familiar memory register controls and repeated equals operations.
- **Calculation history:** stores completed calculations on-device, lets you reload, copy, share, or delete entries, and can automatically remove older history.
- **Personalized display:** offers system, light, dark, and AMOLED themes; dynamic color on supported Android versions; configurable decimal precision and number separators.
- **Everyday controls:** includes clipboard copy/paste, haptic and sound feedback, and an option to keep the screen awake.
- **Adaptive layout:** adjusts the calculator and history presentation for compact and expanded screens.
- **Private by design:** calculations, preferences, and history stay on the device. The app does not require an account, network access, API key, or cloud service.

## Requirements

- Android Studio with Android SDK Platform 37 installed
- JDK 17 or newer (or the JDK bundled with Android Studio)
- Android 8.0 (API 26) or newer to run the app

## Open and run

1. Clone this repository and open its directory in Android Studio.
2. Allow Gradle to sync and install any requested Android SDK components.
3. Select the `app` run configuration and launch it on an emulator or Android device running API 26 or newer.

No credentials or environment files are needed.

## Build and test

Use Android Studio's **Build > Make Project** and **Run > Run 'app'** actions to build and launch the app.

The repository includes a POSIX Gradle wrapper (`gradlew`). On macOS or Linux, run:

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The unit tests cover calculator evaluation and formatting, including decimal precision, precedence, parentheses, percentages, and error cases.

Release builds are minified and require a local `keystore.properties` file and its referenced signing keystore in the project root. Keep both files private and backed up; they are ignored by Git.

## Project structure

```text
app/src/main/java/com/example/
├── data/       Room history and DataStore preferences
├── domain/     Calculator engine, formatting, and domain models
└── ui/         Compose screens, state, components, and theme

app/src/test/   Unit and Robolectric tests
```

## Implementation

- **Kotlin** and **Jetpack Compose** with Material 3
- **Room** for local calculation history
- **Preferences DataStore** for settings, memory, and calculator session state
- **Kotlin coroutines and Flow** for asynchronous state and persistence
- **JUnit** and **Robolectric** for automated tests

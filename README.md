# Lia AI
Generate the Gradle wrapper once (no network was available when this was scaffolded):

    gradle wrapper --gradle-version 9.1.0

Build:

    ./gradlew assembleDirectDebug
    ./gradlew assemblePlayDebug

Test:

    ./gradlew testDirectDebugUnitTest testPlayDebugUnitTest

Release signing: create keystore.properties (git-ignored) with storeFile, storePassword, keyAlias, keyPassword.

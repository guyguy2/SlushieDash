package com.happypuppy.slushiedash

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override SlushieDashTheme.Base",
            stylesV35Xml.contains("SlushieDashTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun manifestDeclaresGameCategorySmallestScreenSizeAndNoInternet() {
        val manifest = File(resolveAppDir(), "src/main/AndroidManifest.xml").readText()
        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\" for Android 16 large screens",
            manifest.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidManifest.xml configChanges must include smallestScreenSize",
            manifest.contains("smallestScreenSize"),
        )
        assertTrue(
            "Slushie Dash must not declare INTERNET permission",
            !manifest.contains("android.permission.INTERNET"),
        )
    }

    @Test
    fun launcherUsesGitHubPagesPrivacyPolicyAndCachesReducedMotion() {
        val launcher = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/slushiedash/AndroidLauncher.kt",
        ).readText()
        assertTrue(
            "AndroidLauncher.kt must reference GitHub Pages privacy policy URL",
            launcher.contains("https://guyguy2.github.io/SlushieDash/privacy.html"),
        )
        assertTrue(
            "AndroidLauncher.kt must not reference happypuppyapps.com",
            !launcher.contains("happypuppyapps.com"),
        )
        assertTrue(
            "AndroidLauncher.kt must not pass ::readSystemReducedMotion directly to avoid per-frame IPC",
            !launcher.contains("systemReducedMotionProvider = ::readSystemReducedMotion"),
        )
        assertTrue(
            "AndroidLauncher.kt must refresh cached reduced-motion state in onResume()",
            launcher.contains("override fun onResume()"),
        )
    }

    @Test
    fun gameOverridesTouchCancelledAndRevealsTitleDuringSplashFade() {
        val gameSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/slushiedash/SlushieDashGdxGame.kt",
        ).readText()
        assertTrue(
            "SlushieDashGdxGame.kt must override touchCancelled() to release held levers on ACTION_CANCEL",
            gameSrc.contains("override fun touchCancelled("),
        )
        assertTrue(
            "SlushieDashGdxGame.kt must check splashController.isRevealingUnderlying for smooth title reveal",
            gameSrc.contains("splashController.isRevealingUnderlying"),
        )
    }
}

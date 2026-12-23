package com.ohmy.zfsync.screenshots

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import kotlinx.coroutines.awaitCancellation
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowTrace
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.screenshotid.AndroidPreviewScreenshotIdBuilder

/**
 * Every @Preview in the app as a screenshot, compared with its baseline in
 * app/src/test/screenshots: the rail that keeps Android pixel-identical through the KMP
 * migration (docs/kmp/PLAN.md). Previews are the single source of what's covered, so a new
 * preview is a new screenshot.
 *
 * One test rather than one per preview, on purpose: the previews' parameters (FakeData) build
 * android.net.Uri values, which only work inside Robolectric's sandbox, so previews have to be
 * found from inside a running test rather than while JUnit lists the tests. Each mismatch is
 * collected, so a failure lists every changed screenshot, not just the first.
 *
 * Endless animations (progress spinners, pulsing tiles) are held at their first frame, see
 * [HoldInfiniteAnimations]: a capture waits for the UI to go idle, which they'd never let happen,
 * and a frame from the middle of one would differ from run to run anyway.
 *
 *  - Verify (CI, every PR): ./gradlew :app:verifyRoborazziDebug
 *  - Record (CI only, by a person): the record-screenshots workflow
 *  - Compare locally, without touching baselines: ./gradlew :app:compareRoborazziDebug
 *  - Only some previews: -Pscreenshots.filter=HomeScreen (matched against the screenshot's name)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class PreviewScreenshotTest {

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun previews() {
        val previews = AndroidComposablePreviewScanner()
            .scanPackageTrees("com.ohmy.zfsync")
            .includePrivatePreviews()
            .getPreviews()
            .filter { filter == null || filter in AndroidPreviewScreenshotIdBuilder(it).build() }
        assertTrue("No previews found: the scan is broken, not the app", previews.isNotEmpty())

        val failures = previews.mapNotNull { preview ->
            val id = AndroidPreviewScreenshotIdBuilder(preview).build()
            val result = runCatching {
                WindowRecomposerPolicy.withFactory({ view -> view.createLifecycleAwareWindowRecomposer(HoldInfiniteAnimations) }) {
                    preview.captureRoboImage("$SCREENSHOT_DIR/$id.png")
                }
            }
            // Robolectric keeps every trace section until a test ends, and an endlessly animating
            // preview (a progress spinner) adds some each frame: cleared per preview, or the
            // previews after it run out of memory.
            ShadowTrace.reset()
            result.exceptionOrNull()
                ?.let { "$id: ${it.message?.lineSequence()?.firstOrNull() ?: it}" }
        }
        if (failures.isNotEmpty()) {
            fail("${failures.size} of ${previews.size} previews differ from their baselines:\n" + failures.joinToString("\n"))
        }
    }

    /** Set by -Pscreenshots.filter, to run only the previews whose screenshot name contains it. */
    private val filter: String? = System.getProperty("screenshots.filter")?.takeIf { it.isNotBlank() }

    private companion object {
        /** Relative to the app module, where Gradle runs unit tests. */
        const val SCREENSHOT_DIR = "src/test/screenshots"
    }
}

/**
 * Compose runs every endless animation through its window's [InfiniteAnimationPolicy]; this one
 * never lets them start, so they show their first frame and the UI can go idle. The same hook
 * Compose's own test framework uses.
 */
private object HoldInfiniteAnimations : InfiniteAnimationPolicy {
    override suspend fun <R> onInfiniteOperation(block: suspend () -> R): R = awaitCancellation()
}

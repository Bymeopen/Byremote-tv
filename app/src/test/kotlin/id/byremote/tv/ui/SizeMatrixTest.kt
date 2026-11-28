package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.testTag
import id.byremote.tv.R
import id.byremote.tv.controller.ui.*
import id.byremote.tv.ui.screens.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Matriks ukuran layar: HP kecil hingga tablet, potret dan lanskap. Cincin D-pad harus utuh di dalam layar dan kontrol inti ada. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class SizeMatrixBase {
    @get:Rule val rule = createComposeRule()
    private val ui = States.ui(States.v2(), States.hid(), States.ir(), volume = VolumeLevel(7, 15, false), app = "com.app")
    private fun str(id: Int) = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)
    protected fun check(minRing: Int, visible: Boolean = false) {
        val s = Settings()
        rule.setContent { Themed(s) { RemoteScreen("TV", ui, s, NavMode.DPAD, false, 0, FakeActions(), sheetModel = KeyboardSheetModel(SheetPosition.PEEK)) } }
        val root = rule.onRoot().getBoundsInRoot()
        val ring = rule.onNodeWithTag("dpad_ring").getBoundsInRoot()
        assertTrue("cincin ${ring.right - ring.left} < $minRing", ring.right - ring.left >= minRing.dp)
        assertTrue("cincin keluar kiri/kanan", ring.left >= 0.dp && ring.right <= root.right)
        for (d in listOf(R.string.cd_up, R.string.cd_ok, R.string.cd_back, R.string.cd_mute, R.string.cd_settings)) {
            // Layar yang tidak menggulir: kontrol inti harus terlihat di jendela, bukan sekadar ada di pohon semantik.
            val n = rule.onNodeWithContentDescription(str(d)); if (visible) n.assertIsDisplayed() else n.assertExists()
        }
    }
}

@Config(sdk = [34], qualifiers = "w320dp-h568dp-xhdpi")
class SizeMatrixPhoneSmallTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(120)
}

@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
class SizeMatrixPhoneOldTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(160)
}

@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class SizeMatrixPhoneTallTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(200, visible = true)
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SizeMatrixPhoneStdTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(200, visible = true)
}

@Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
class SizeMatrixPhoneLandscapeTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(160)
}

@Config(sdk = [34], qualifiers = "w673dp-h841dp-420dpi")
class SizeMatrixFoldTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(200, visible = true)
}

@Config(sdk = [34], qualifiers = "w800dp-h1280dp-xhdpi")
class SizeMatrixTabletPortraitTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(200, visible = true)
}

@Config(sdk = [34], qualifiers = "w1280dp-h800dp-xhdpi")
class SizeMatrixTabletLandscapeTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(200, visible = true)
}

@Config(sdk = [34], qualifiers = "w1024dp-h600dp-mdpi")
class SizeMatrixTablet10LandTest : SizeMatrixBase() {
    @Test fun remoteFits() = check(160)
}

/** Regresi review: batas lebar isi layar sekunder harus benar-benar berlaku di tablet (urutan modifier widthIn/fillMaxSize). */
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-xhdpi")
class SizeMatrixScaffoldWidthTest : SizeMatrixBase() {
    @Test fun secondaryContentIsCappedOnTablet() {
        val s = Settings()
        rule.setContent { Themed(s) { ScreenScaffold("T", null) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxWidth().height(10.dp).testTag("c")) } } }
        val b = rule.onNodeWithTag("c").getBoundsInRoot()
        assertTrue("lebar ${b.right - b.left}", b.right - b.left <= Layout.CONTENT_MAX_DP.dp)
    }
}

/** Regresi emulator: pada font 2,0 label tab terpotong; tab tetap ada dan dapat dijangkau lewat nama aksesibilitasnya. */
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class SizeMatrixFont2Test : SizeMatrixBase() {
    @Test fun sheetTabsStayReachableAtLargeFont() {
        check(120)
        rule.onNodeWithContentDescription(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.tab_numbers)).assertExists()
    }
}

/** Regresi pengukuran: pada tinggi menengah cincin tidak boleh turun di bawah ukuran standar 232 dp (menggulir bila tidak muat). */
@Config(sdk = [34], qualifiers = "w411dp-h735dp-420dpi")
class SizeMatrixPhoneMid735Test : SizeMatrixBase() {
    @Test fun remoteKeepsStandardRing() = check(232)
}

@Config(sdk = [34], qualifiers = "w411dp-h700dp-420dpi")
class SizeMatrixPhoneMid700Test : SizeMatrixBase() {
    @Test fun remoteKeepsStandardRing() = check(232)
}

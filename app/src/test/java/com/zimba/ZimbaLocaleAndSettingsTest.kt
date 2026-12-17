package com.zimba

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zimba.app.AppLanguage
import com.zimba.app.LocaleManager
import com.zimba.gamespace.PerGameSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZimbaLocaleAndSettingsTest {

    @Test
    fun `locale manager switches between Indonesian and English`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LocaleManager.init(context)

        LocaleManager.setLanguage(context, AppLanguage.ENGLISH)
        val enStrings = LocaleManager.strings()
        assertEquals("SETTINGS", enStrings.settingsTitle)
        assertEquals("SHIZUKU READY", enStrings.touchEngineReadyShizuku)

        LocaleManager.setLanguage(context, AppLanguage.INDONESIA)
        val idStrings = LocaleManager.strings()
        assertEquals("PENGATURAN", idStrings.settingsTitle)
        assertEquals("SHIZUKU SIAP", idStrings.touchEngineReadyShizuku)
        assertNotEquals(enStrings.navSettings, idStrings.navSettings)
    }

    @Test
    fun `default per game settings preserve stock resolution scale`() {
        val defaults = PerGameSettings(packageName = "com.dts.freefiremax")
        assertEquals(1.0f, defaults.resolutionScale, 0.001f)
    }
}

package com.zimba.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.zimba.gamespace.PerGameSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val code: String, val displayName: String) {
    INDONESIA("id", "Indonesia"),
    ENGLISH("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: INDONESIA
    }
}

data class ZimbaStrings(
    val navGames: String,
    val navTouch: String,
    val navLab: String,
    val navSettings: String,
    val navAbout: String,
    val enterGameSpaceTop: String,
    val enterGameSpaceTitle: String,
    val gameLibrary: String,
    val noGamesTitle: String,
    val noGamesSubtitle: String,
    val addApp: String,
    val playBtn: String,
    val readyToPlay: String,
    val tuningBtn: String,
    val modeGameSpace: String,
    val modeDirect: String,
    val activeFeatures: String,
    val playViaGameSpace: String,
    val playDirect: String,
    val settingsTitle: String,
    val languageTitle: String,
    val languageSubtitle: String,
    val privilegeStatus: String,
    val lastShellStatus: String,
    val grantShizuku: String,
    val activationGuide: String,
    val rootFallback: String,
    val requiredPermissions: String,
    val touchEnginePermTitle: String,
    val grantedLabel: String,
    val grantedShizukuLabel: String,
    val grantBtn: String,
    val bgKillerTitle: String,
    val defaultOverridesTitle: String,
    val restoreAllSettings: String,
    val settingsRestoredMsg: String,
    val touchEngineTitle: String,
    val touchEngineSubtitle: String,
    val touchEngineReadyShizuku: String,
    val touchEngineReadyAcc: String,
    val touchEngineNeedPerm: String,
    val accessibilityBanner: String,
    val enableBtn: String,
    val sensitivityTitle: String,
    val sensitivityEnable: String,
    val touchAcceleration: String,
    val sensitivityY: String,
    val sensitivityX: String,
    val dragAreaBtn: String,
    val dragAreaDoneBtn: String,
    val cancelBtn: String,
    val saveBtn: String,
    val hudDragAreaTile: String,
    val hudNotificationsTile: String,
    val hudEndRestore: String,
    val hudHeatAlert: String,
    val hudDoneAreaChip: String,
    val aboutTitle: String,
    val aboutDisclaimerTitle: String,
    val aboutDisclaimer: String,
    val aboutSafetySub: String,
    val aboutCreditsTitle: String
)

object LocaleManager {
    private val _language = MutableStateFlow(AppLanguage.INDONESIA)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun init(context: Context) {
        _language.value = PerGameSettingsRepository.getAppLanguage(context)
    }

    fun setLanguage(context: Context, lang: AppLanguage) {
        PerGameSettingsRepository.setAppLanguage(context, lang)
        _language.value = lang
    }

    fun strings(lang: AppLanguage = _language.value): ZimbaStrings {
        return when (lang) {
            AppLanguage.INDONESIA -> ZimbaStrings(
                navGames = "Games",
                navTouch = "Touch",
                navLab = "Lab",
                navSettings = "Pengaturan",
                navAbout = "Tentang",
                enterGameSpaceTop = "Masuk ke",
                enterGameSpaceTitle = "Game Space",
                gameLibrary = "Perpustakaan Game",
                noGamesTitle = "Belum ada game terdeteksi",
                noGamesSubtitle = "Pasang game (misal Free Fire MAX) atau ketuk Tambah + untuk menyematkan aplikasi ke Zimba Game Space.",
                addApp = "Tambah +",
                playBtn = "Main",
                readyToPlay = "SIAP DIMAINKAN",
                tuningBtn = "Atur",
                modeGameSpace = "Game Space",
                modeDirect = "Langsung",
                activeFeatures = "YANG AKTIF",
                playViaGameSpace = "Main (VIA GAME SPACE)",
                playDirect = "Main Langsung",
                settingsTitle = "PENGATURAN",
                languageTitle = "Bahasa / Language",
                languageSubtitle = "Pilih bahasa tampilan aplikasi Zimba",
                privilegeStatus = "Status Hak Istimewa",
                lastShellStatus = "Status shell terakhir",
                grantShizuku = "Izinkan Shizuku",
                activationGuide = "Panduan Aktivasi",
                rootFallback = "Cadangan Root",
                requiredPermissions = "Izin Sistem Android",
                touchEnginePermTitle = "Mesin Sentuh (Auto Drag & Macro)",
                grantedLabel = "AKTIF",
                grantedShizukuLabel = "SHIZUKU",
                grantBtn = "Izinkan",
                bgKillerTitle = "Daftar Pembersih Latar",
                defaultOverridesTitle = "Setelan Bawaan Per-Game",
                restoreAllSettings = "Pulihkan semua pengaturan",
                settingsRestoredMsg = "Semua pengaturan layar, refresh rate & DND dipulihkan.",
                touchEngineTitle = "MESIN SENTUH",
                touchEngineSubtitle = "Auto Drag • Macro • Sensitivitas",
                touchEngineReadyShizuku = "SHIZUKU SIAP",
                touchEngineReadyAcc = "AKSESIBILITAS AKTIF",
                touchEngineNeedPerm = "BUTUH IZIN",
                accessibilityBanner = "Aktifkan Layanan Aksesibilitas Zimba jika tidak memakai Shizuku.",
                enableBtn = "Aktifkan",
                sensitivityTitle = "Sensitivitas",
                sensitivityEnable = "Aktifkan Sensitivitas",
                touchAcceleration = "Akselerasi Sentuhan",
                sensitivityY = "Sensitivitas Y",
                sensitivityX = "Sensitivitas X",
                dragAreaBtn = "Area Drag (Atur posisi)",
                dragAreaDoneBtn = "Selesai Atur Area",
                cancelBtn = "BATAL",
                saveBtn = "SIMPAN",
                hudDragAreaTile = "Area Drag",
                hudNotificationsTile = "Notifikasi",
                hudEndRestore = "Akhiri Boost & Pulihkan",
                hudHeatAlert = "Suhu > 42°C! Ketuk Kill BG.",
                hudDoneAreaChip = "Selesai Area",
                aboutTitle = "TENTANG ZIMBA",
                aboutDisclaimerTitle = "Penafian & Jaminan Keamanan",
                aboutDisclaimer = "Zimba menggunakan API debugging sistem resmi untuk optimasi performa yang sah. Aplikasi ini tidak melakukan kecurangan dalam game.",
                aboutSafetySub = "Tanpa akses /proc/<pid>/mem, tanpa injeksi biner native, dan pemulihan layar otomatis setelah keluar dari game.",
                aboutCreditsTitle = "Kredit & Teknologi"
            )

            AppLanguage.ENGLISH -> ZimbaStrings(
                navGames = "Games",
                navTouch = "Touch",
                navLab = "Lab",
                navSettings = "Settings",
                navAbout = "About",
                enterGameSpaceTop = "Enter",
                enterGameSpaceTitle = "Game Space",
                gameLibrary = "Game Library",
                noGamesTitle = "No games detected yet",
                noGamesSubtitle = "Install a game (e.g. Free Fire MAX) or tap Add + to pin any app to Zimba Game Space.",
                addApp = "Add +",
                playBtn = "Play",
                readyToPlay = "READY TO PLAY",
                tuningBtn = "Tuning",
                modeGameSpace = "Game Space",
                modeDirect = "Direct",
                activeFeatures = "ACTIVE FEATURES",
                playViaGameSpace = "Play (VIA GAME SPACE)",
                playDirect = "Launch Direct",
                settingsTitle = "SETTINGS",
                languageTitle = "Language / Bahasa",
                languageSubtitle = "Choose Zimba display language",
                privilegeStatus = "Privilege Status",
                lastShellStatus = "Last shell status",
                grantShizuku = "Grant Shizuku",
                activationGuide = "Activation Guide",
                rootFallback = "Root Fallback",
                requiredPermissions = "Required Android Permissions",
                touchEnginePermTitle = "Touch Engine (Auto Drag & Macro)",
                grantedLabel = "GRANTED",
                grantedShizukuLabel = "SHIZUKU",
                grantBtn = "Grant",
                bgKillerTitle = "Background Killer List",
                defaultOverridesTitle = "Default Per-Game Overrides",
                restoreAllSettings = "Restore all settings",
                settingsRestoredMsg = "All display, refresh rate, and DND settings restored.",
                touchEngineTitle = "TOUCH ENGINE",
                touchEngineSubtitle = "Auto Drag • Macro • Sensitivity",
                touchEngineReadyShizuku = "SHIZUKU READY",
                touchEngineReadyAcc = "ACCESSIBILITY ON",
                touchEngineNeedPerm = "SETUP NEEDED",
                accessibilityBanner = "Enable Zimba Touch Accessibility Service if Shizuku is not connected.",
                enableBtn = "Enable",
                sensitivityTitle = "Sensitivity",
                sensitivityEnable = "Enable Sensitivity",
                touchAcceleration = "Touch Acceleration",
                sensitivityY = "Y Sensitivity",
                sensitivityX = "X Sensitivity",
                dragAreaBtn = "Drag Area (Adjust bounds)",
                dragAreaDoneBtn = "Finish Drag Area",
                cancelBtn = "CANCEL",
                saveBtn = "SAVE",
                hudDragAreaTile = "Drag Area",
                hudNotificationsTile = "Do Not Disturb",
                hudEndRestore = "End Boost & Restore",
                hudHeatAlert = "Heat > 42°C! Tap Kill BG.",
                hudDoneAreaChip = "Done Area",
                aboutTitle = "ABOUT ZIMBA",
                aboutDisclaimerTitle = "Disclaimer & Safety Guarantee",
                aboutDisclaimer = "Zimba uses documented system debugging APIs for legitimate performance tuning. This app does not perform in-game cheating.",
                aboutSafetySub = "Zero /proc/<pid>/mem access, zero native binary injection, and automatic display restoration upon exiting every boosted game.",
                aboutCreditsTitle = "Credits & Technology"
            )
        }
    }

    @Composable
    fun rememberStrings(): ZimbaStrings {
        val lang by language.collectAsState()
        return strings(lang)
    }
}

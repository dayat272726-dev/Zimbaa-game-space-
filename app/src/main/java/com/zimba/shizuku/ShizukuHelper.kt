package com.zimba.shizuku

import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

enum class PrivilegeMode(val label: String) {
    NONE("Inactive"),
    SHIZUKU_ADB("Shizuku (ADB / Wireless)"),
    SHIZUKU_ROOT("Shizuku (Root)"),
    ROOT_SU("Direct Root (su)")
}

data class PrivilegeState(
    val shizukuInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val hasPermission: Boolean = false,
    val isRootAvailable: Boolean = false,
    val useRootFallback: Boolean = false,
    val privilegeMode: PrivilegeMode = PrivilegeMode.NONE,
    val lastCommand: String = "",
    val lastResultSummary: String = "Ready"
) {
    val isConnected: Boolean
        get() = (isBinderAlive && hasPermission) || (useRootFallback && isRootAvailable)
}

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0
}

/**
 * Privilege and shell command manager powered by Shizuku API 13.1.5
 * with optional direct Root (`su -c`) fallback when enabled by user.
 */
object ShizukuHelper {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_PERMISSION = 0

    private val _state = MutableStateFlow(PrivilegeState())
    val state: StateFlow<PrivilegeState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshState()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_PERMISSION) {
                val granted = grantResult == PackageManager.PERMISSION_GRANTED
                _state.update {
                    it.copy(
                        hasPermission = granted,
                        lastResultSummary = if (granted) {
                            "Shizuku permission granted"
                        } else {
                            "Shizuku permission denied"
                        }
                    )
                }
                refreshState()
            }
        }

    fun init(context: Context) {
        try {
            if (!initialized) {
                initialized = true
                try {
                    Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                    Shizuku.addBinderDeadListener(binderDeadListener)
                    Shizuku.addRequestPermissionResultListener(permissionResultListener)
                } catch (t: Throwable) {
                    Log.e("Zimba", "Shizuku listener registration skipped/failed", t)
                }
            }
            val installed = isPackageInstalled(context, SHIZUKU_PACKAGE)
            val rootFound = checkRootBinary()
            _state.update {
                it.copy(
                    shizukuInstalled = installed,
                    isRootAvailable = rootFound
                )
            }
            refreshState()
        } catch (t: Throwable) {
            Log.e("Zimba", "ShizukuHelper.init failed", t)
        }
    }

    fun refreshState(context: Context? = null) {
        val installed = if (context != null) {
            isPackageInstalled(context, SHIZUKU_PACKAGE)
        } else {
            _state.value.shizukuInstalled
        }

        val binderAlive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

        val permissionGranted = if (binderAlive) {
            try {
                if (Shizuku.isPreV11()) {
                    false
                } else {
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                }
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }

        val uid = if (binderAlive && permissionGranted) {
            try {
                Shizuku.getUid()
            } catch (_: Throwable) {
                -1
            }
        } else {
            -1
        }

        val current = _state.value
        val mode = when {
            binderAlive && permissionGranted && uid == 0 -> PrivilegeMode.SHIZUKU_ROOT
            binderAlive && permissionGranted -> PrivilegeMode.SHIZUKU_ADB
            current.useRootFallback && current.isRootAvailable -> PrivilegeMode.ROOT_SU
            else -> PrivilegeMode.NONE
        }

        _state.update {
            it.copy(
                shizukuInstalled = installed,
                isBinderAlive = binderAlive,
                hasPermission = permissionGranted,
                privilegeMode = mode
            )
        }
    }

    fun setUseRootFallback(enabled: Boolean) {
        _state.update { it.copy(useRootFallback = enabled) }
        refreshState()
    }

    fun isShizukuRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun hasPermission(): Boolean {
        if (!isShizukuRunning()) return false
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun isActive(): Boolean = _state.value.isConnected

    /**
     * Triggers the standard Shizuku runtime permission request dialog.
     * Returns true if already granted or request was dispatched.
     */
    fun requestPermission(): Boolean {
        if (!isShizukuRunning()) {
            _state.update {
                it.copy(lastResultSummary = "Shizuku service is not running")
            }
            return false
        }
        return try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshState()
                true
            } else {
                Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
                true
            }
        } catch (t: Throwable) {
            _state.update {
                it.copy(lastResultSummary = "Permission error: ${t.message}")
            }
            false
        }
    }

    /**
     * Executes a privileged shell command through Shizuku IShizukuService,
     * or `su -c` if Root fallback is enabled and available.
     */
    suspend fun exec(
        command: String,
        timeoutMs: Long = 5000L,
        trackHistory: Boolean = true
    ): ShellResult =
        withContext(Dispatchers.IO) {
            val current = _state.value
            if (current.isBinderAlive && current.hasPermission) {
                val result = withTimeoutOrNull(timeoutMs) {
                    execViaShizuku(command)
                } ?: ShellResult(-1, "", "Command timed out after ${timeoutMs}ms")
                if (trackHistory) {
                    recordCommand(command, result)
                }
                return@withContext result
            }

            if (current.useRootFallback && current.isRootAvailable) {
                val result = withTimeoutOrNull(timeoutMs) {
                    execViaSu(command)
                } ?: ShellResult(-1, "", "Root command timed out")
                if (trackHistory) {
                    recordCommand(command, result)
                }
                return@withContext result
            }

            val result = ShellResult(
                exitCode = -1,
                stdout = "",
                stderr = "Privileged shell unavailable. Start Shizuku via Wireless Debugging."
            )
            if (trackHistory) {
                recordCommand(command, result)
            }
            result
        }

    private fun execViaShizuku(command: String): ShellResult {
        return try {
            val binder = Shizuku.getBinder()
                ?: return ShellResult(-1, "", "Shizuku binder is null")
            val service = IShizukuService.Stub.asInterface(binder)
            val process = service.newProcess(arrayOf("sh", "-c", command), null, null)
                ?: return ShellResult(-1, "", "Failed to spawn Shizuku process")

            try {
                val stdout = readStream(process.inputStream)
                val stderr = readStream(process.errorStream)
                val exitCode = process.waitFor()
                ShellResult(exitCode, stdout.trim(), stderr.trim())
            } finally {
                try {
                    process.destroy()
                } catch (_: Throwable) {
                }
            }
        } catch (t: Throwable) {
            ShellResult(-1, "", t.message ?: "Shizuku execution failed")
        }
    }

    private fun execViaSu(command: String): ShellResult {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(false)
                .start()
            val stdout = process.inputStream.bufferedReader().use { it.readText() }
            val stderr = process.errorStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            ShellResult(exitCode, stdout.trim(), stderr.trim())
        } catch (t: Throwable) {
            ShellResult(-1, "", t.message ?: "Root execution failed")
        }
    }

    private fun readStream(pfd: ParcelFileDescriptor?): String {
        if (pfd == null) return ""
        return try {
            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                BufferedReader(InputStreamReader(input)).readText()
            }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun recordCommand(command: String, result: ShellResult) {
        val summary = if (result.isSuccess) {
            "OK: ${result.stdout.take(60).ifBlank { "exit 0" }}"
        } else {
            "ERR(${result.exitCode}): ${result.stderr.take(60)}"
        }
        _state.update {
            it.copy(
                lastCommand = command,
                lastResultSummary = summary
            )
        }
    }

    private fun checkRootBinary(): Boolean {
        return try {
            val paths = arrayOf(
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/su/bin/su",
                "/data/local/xbin/su",
                "/data/local/bin/su"
            )
            paths.any { java.io.File(it).exists() }
        } catch (_: Throwable) {
            false
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }
}

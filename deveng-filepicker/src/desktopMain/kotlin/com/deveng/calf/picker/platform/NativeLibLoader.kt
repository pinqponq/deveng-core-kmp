package com.deveng.calf.picker.platform

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val LIB_NAME = "calf_filepicker_native"

/**
 * Where the native library of this system is expected in the app's resources: native/<os>-<arch>/<libFileName>.
 * Returns null for a system the library is not built for.
 */
internal fun resolveNativeLibraryResourcePath(
    osName: String = System.getProperty("os.name").orEmpty(),
    osArch: String = System.getProperty("os.arch").orEmpty(),
): String? {
    val lowercaseOsName = osName.lowercase()
    val (osPart, libFileName) = when {
        "mac" in lowercaseOsName || "darwin" in lowercaseOsName -> "macos" to "lib$LIB_NAME.dylib"
        "win" in lowercaseOsName -> "windows" to "$LIB_NAME.dll"
        "nux" in lowercaseOsName || "nix" in lowercaseOsName -> "linux" to "lib$LIB_NAME.so"
        else -> return null
    }

    val archPart = when (osArch.lowercase()) {
        "aarch64", "arm64" -> "arm64"
        "amd64", "x86_64" -> "x64"
        else -> return null
    }

    return "native/$osPart-$archPart/$libFileName"
}

internal fun isNativeLibraryPackaged(resourcePath: String? = resolveNativeLibraryResourcePath()): Boolean =
    resourcePath != null && PlatformFilePicker::class.java.classLoader?.getResource(resourcePath) != null

/**
 * Loads the native file picker library from JAR resources.
 *
 * It is extracted to a user-scoped cache directory and loaded via [System.load].
 *
 * Called once from [NativeFilePickerBridge]'s object init block
 */
internal fun loadNativeLibrary() {
    val resourcePath = resolveNativeLibraryResourcePath()
        ?: error("Unsupported system: ${System.getProperty("os.name")} ${System.getProperty("os.arch")}")

    val inputStream: InputStream = NativeFilePickerBridge::class.java.classLoader
        ?.getResourceAsStream(resourcePath)
        ?: error(
            "Native library not found in JAR resources at '$resourcePath'. " +
                "Ensure the native library is built for this system."
        )

    // Use a user-scoped cache directory to avoid shared /tmp security risks
    val userHome = System.getProperty("user.home") ?: System.getProperty("java.io.tmpdir")
    val cacheDir = File(userHome, ".cache/calf-filepicker")
    cacheDir.mkdirs()

    val targetFile = File(cacheDir, File(resourcePath).name)

    inputStream.use { input ->
        val bytes = input.readBytes()
        val tempFile = Files.createTempFile(cacheDir.toPath(), "calf-native-", ".tmp")
        try {
            Files.write(tempFile, bytes)
            try {
                Files.move(tempFile, targetFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                // ATOMIC_MOVE not supported on this filesystem, fallback to regular move
                Files.move(tempFile, targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            Files.deleteIfExists(tempFile)
            throw IllegalStateException("Failed to extract native file picker library to '$targetFile': ${e.message}", e)
        }
    }

    @Suppress("UnsafeDynamicallyLoadedCode")
    System.load(targetFile.absolutePath)
}

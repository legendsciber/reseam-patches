package app.reseam.patches.stickwarlegacy

import app.reseam.patch.CompatiblePackage
import app.reseam.patch.FileScope

const val STICK_WAR_PACKAGE_NAME = "com.maxgames.stickwarlegacy"
const val STICK_WAR_VERSION_NAME = "2026.1.3480"
const val STICK_WAR_VERSION_CODE = 2026004480

val COMPATIBILITY_STICK_WAR = CompatiblePackage(
    name = STICK_WAR_PACKAGE_NAME,
    versions = listOf(STICK_WAR_VERSION_NAME),
    versionCodes = listOf(STICK_WAR_VERSION_CODE),
)

/**
 * Reads a file from the base APK or, when the app ships as split APKs (for example a
 * `split_config.arm64_v8a.apk`), from the split that holds it. Returns the component scope and
 * its bytes so the caller writes the changed file back into the same component.
 */
internal fun FileScope.readFromComponents(path: String): Pair<FileScope, ByteArray>? {
    read(path)?.let { return this to it }
    for (name in components()) {
        val component = component(name)
        component.read(path)?.let { return component to it }
    }
    return null
}

internal fun FileScope.describeComponents(): String {
    val names = components()
    return if (names.isEmpty()) "base APK only" else names.joinToString(", ")
}

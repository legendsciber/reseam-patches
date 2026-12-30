package app.reseam.patches.stickwarlegacy

import app.reseam.patch.CompatiblePackage

const val STICK_WAR_PACKAGE_NAME = "com.maxgames.stickwarlegacy"
const val STICK_WAR_VERSION_NAME = "2026.1.3480"
const val STICK_WAR_VERSION_CODE = 2026004480

val COMPATIBILITY_STICK_WAR = CompatiblePackage(
    name = STICK_WAR_PACKAGE_NAME,
    versions = listOf(STICK_WAR_VERSION_NAME),
    versionCodes = listOf(STICK_WAR_VERSION_CODE),
)

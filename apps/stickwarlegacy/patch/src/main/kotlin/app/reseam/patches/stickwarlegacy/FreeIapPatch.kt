package app.reseam.patches.stickwarlegacy

import app.reseam.patch.patch

// InAppBilling.Purchase(string productId, string analyticsEventName):
//   0xEFACB4  bl IsNonConsumableAlreadyOwned(string)
//   0xEFACB8  tbz w0, #0, normal_billing_path
//   0xEFACBC  ... already-owned path: GetPurchaseDataBySku -> GiveItemsForPurchase -> RaisePurchaseEnded(true)
// Removing the conditional makes every purchase take the game's own instant-grant path
// without launching Google Play billing. The libil2cpp.so text is PairIP-encrypted in
// the APK and is restored by stickWarRemoveGooglePlayRequirement first.
private const val PURCHASE_DISPATCH_SITE = 0xEF6CB8
private val PURCHASE_DISPATCH_ORIGINAL = byteArrayOf(0x00, 0x08, 0x00, 0x36)
private val PURCHASE_DISPATCH_PATCHED = byteArrayOf(0x1F, 0x20, 0x03, 0xD5.toByte())

val stickWarFreeIap = patch(StickWarLegacyStrings.stickWarFreeIap) {
    description(StickWarLegacyStrings.stickWarFreeIapDescription)
    compatibleWith(COMPATIBILITY_STICK_WAR)
    dependsOn(stickWarRemoveGooglePlayRequirement)

    execute {
        val versionCode = manifest.versionCode
        check(versionCode == STICK_WAR_VERSION_CODE) {
            "Expected Stick War: Legacy version code $STICK_WAR_VERSION_CODE, found $versionCode"
        }

        val path = "lib/arm64-v8a/libil2cpp.so"
        val (scope, bytes) = files.readFromComponents(path)
            ?: error(
                "Missing $path. If the app is split, add its arm64-v8a split APK too. " +
                    "Loaded components: ${files.describeComponents()}",
            )
        val end = PURCHASE_DISPATCH_SITE + PURCHASE_DISPATCH_ORIGINAL.size
        if (end > bytes.size) {
            error("libil2cpp.so purchase dispatch site is out of bounds")
        }
        for (i in PURCHASE_DISPATCH_ORIGINAL.indices) {
            if (bytes[PURCHASE_DISPATCH_SITE + i] != PURCHASE_DISPATCH_ORIGINAL[i]) {
                error("Unexpected libil2cpp.so purchase dispatch instructions")
            }
        }
        PURCHASE_DISPATCH_PATCHED.copyInto(bytes, PURCHASE_DISPATCH_SITE)
        scope.writeStored(path, bytes)
        log.info("Patched libil2cpp.so purchase dispatch at 0x${PURCHASE_DISPATCH_SITE.toString(16)}")
    }
}

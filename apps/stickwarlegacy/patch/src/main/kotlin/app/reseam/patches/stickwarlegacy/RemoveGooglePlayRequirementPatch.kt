package app.reseam.patches.stickwarlegacy

import app.reseam.patch.BytecodeScope
import app.reseam.patch.ManifestScope
import app.reseam.patch.Type
import app.reseam.patch.addMethod
import app.reseam.patch.alwaysReturn
import app.reseam.patch.alwaysReturnNull
import app.reseam.patch.before
import app.reseam.patch.className
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Method
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.descriptor
import app.reseam.patch.dex.methodRef
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.types.EncodedVal
import app.reseam.patch.types.FieldRef
import app.reseam.stickwarlegacy.bindings.PairIpBridge

private const val PAIRIP_APPLICATION = "com.pairip.application.Application"
private const val PAIRIP_LICENSE_ACTIVITY = "com.pairip.licensecheck.LicenseActivity"
private const val PLAY_LICENSE_PERMISSION = "com.android.vending.CHECK_LICENSE"

private val pairIpApplicationAttach =
    klass("Lcom/pairip/application/Application;").method("attachBaseContext") {
        params(Type.Context)
        returns(Type.Void)
    }

private val pairIpApplicationClinit = klass("Lcom/pairip/application/Application;").method("<clinit>")

private val pairIpStartupLauncher =
    klass("Lcom/pairip/StartupLauncher;").method("launch") {
        params()
        returns(Type.Void)
    }

private val pairIpVmRunnerClinit = klass("Lcom/pairip/VMRunner;").method("<clinit>")

private val pairIpVmRunnerInvoke =
    klass("Lcom/pairip/VMRunner;").method("invoke") {
        params(Type.String, "[Ljava/lang/Object;")
        returns(Type.Object)
    }

val stickWarRemoveGooglePlayRequirement =
    patch(StickWarLegacyStrings.stickWarRemoveGooglePlayRequirement) {
        description(StickWarLegacyStrings.stickWarRemoveGooglePlayRequirementDescription)
        compatibleWith(COMPATIBILITY_STICK_WAR)

        execute {
            transformManifest(manifest)
            NativeLibraryPatcher.applyTo(files)

            restorePairIpStringFields(bytecode)

            // Restore the reflective lifecycle callback Method fields before the Application
            // class finishes initializing, then neutralize the mandatory pre-context PairIP
            // startup program and the native integrity entry points.
            val applicationClass = klass("Lcom/pairip/application/Application;")
            val restorePairIpFields =
                applicationClass.addMethod(
                    "restorePairIpFields",
                    "()V",
                    AccessFlags.PRIVATE or AccessFlags.STATIC,
                ) {
                    for (entry in PAIRIP_METHOD_FIELDS) {
                        val parameters =
                            entry.parameterDescriptors.joinToString(",") { className(it) }
                        val callbackMethod = call(
                            PairIpBridge.findCallbackMethod,
                            string(className(entry.targetClass)),
                            string(entry.targetMethod),
                            string(parameters),
                        )
                        setStatic(
                            FieldRef(
                                entry.holderClass,
                                entry.fieldName,
                                "Ljava/lang/reflect/Method;",
                            ),
                            callbackMethod,
                        )
                    }
                    returnVoid()
                }
            pairIpApplicationClinit.before { call(restorePairIpFields) }
            pairIpStartupLauncher.alwaysReturn()
            pairIpVmRunnerClinit.alwaysReturn()
            pairIpVmRunnerInvoke.alwaysReturnNull()

            val attach = pairIpApplicationAttach.method
            val setContextIndex =
                attach.uniqueMethodCallIndex("Lcom/pairip/VMRunner;->setContext")
            val signatureCheckIndex =
                attach.uniqueMethodCallIndex("Lcom/pairip/SignatureCheck;->verifyIntegrity")
            val licenseCheckIndex =
                attach.uniqueMethodCallIndex("Lcom/pairip/licensecheck/LicenseClient;->checkLicense")

            if (!(setContextIndex < signatureCheckIndex && signatureCheckIndex < licenseCheckIndex)) {
                error("Unexpected PairIP application startup order")
            }

            // Keep VMRunner.setContext() and the wrapper itself; the mandatory startup,
            // signature and Play licensing launch gates are neutralized.
            val nop = buildInstructions { nop() }.single()
            attach.replaceInstruction(signatureCheckIndex, nop)
            attach.replaceInstruction(licenseCheckIndex, nop)

            log.info("Removed PairIP startup, signature and Play license checks")
        }
    }

private fun transformManifest(manifest: ManifestScope) {
    val packageName = manifest.packageName
    check(packageName == STICK_WAR_PACKAGE_NAME) {
        "Unexpected package: $packageName"
    }

    val versionCode = manifest.versionCode
    check(versionCode == STICK_WAR_VERSION_CODE) {
        "Expected Stick War: Legacy version code $STICK_WAR_VERSION_CODE, found $versionCode"
    }

    manifest.edit {
        val manifestRoot = root
        check(manifestRoot.tag == "manifest") { "AndroidManifest.xml has no manifest root" }

        val application = findByTag("application").firstOrNull()
            ?: error("AndroidManifest.xml has no application element")
        val applicationName = application["android:name"]
        check(applicationName == PAIRIP_APPLICATION) {
            "Unexpected application class: $applicationName"
        }

        val permissions = manifestRoot.children.filter {
            it.tag == "uses-permission" && it["android:name"] == PLAY_LICENSE_PERMISSION
        }
        val activities = application.children.filter {
            it.tag == "activity" && it["android:name"] == PAIRIP_LICENSE_ACTIVITY
        }

        check(permissions.size == 1) {
            "Expected one Play licensing permission, found ${permissions.size}"
        }
        check(activities.size == 1) {
            "Expected one PairIP license activity, found ${activities.size}"
        }

        permissions.single().remove()
        activities.single().remove()
    }
}

private fun restorePairIpStringFields(bytecode: BytecodeScope) {
    // The pre-context PairIP program normally decrypts these static String fields.
    // With that program neutralized, encode the values directly into each holder class.
    for ((classType, fields) in PAIRIP_STRING_FIELDS) {
        val holderClass = bytecode.findClass(classType)
            ?: error("Missing PairIP string holder class $classType")
        for ((fieldName, value) in fields) {
            holderClass.setStaticFieldValue(fieldName, EncodedVal.StringVal(value))
        }
    }
}

private fun Method.uniqueMethodCallIndex(descriptorPrefix: String): Int {
    val matches = instructions.mapIndexedNotNull { index, instruction ->
        val reference = instruction.methodRef
        index.takeIf { reference != null && reference.descriptor.startsWith(descriptorPrefix) }
    }
    if (matches.size != 1) {
        error("Expected one call to $descriptorPrefix, found ${matches.size}")
    }
    return matches.single()
}

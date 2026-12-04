package app.barssharp.okey101

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

/**
 * v4: Trace existing ad loading, display and credit-validation events.
 *
 * Does NOT modify any method return values. Does NOT remove ads, grant
 * rewards, change credit validation, write network traffic or log identifiers.
 *
 * The app-private log can be copied to the clipboard from a one-time dialog
 * on startup, without ADB or an additional 280-MB APK upload.
 */
@Suppress("unused")
val okey101OnDeviceDiagnosticsV4Patch = bytecodePatch(
    name = "101 Okey Plus — v4 cihaz ici reklam tanilama",
    description = "ADB gerekmez. Reklam yukleme ve odul dogrulama olaylarini, hata kodlarini gizlilik koruyarak loglar. Oyunu yeniden acinca logu kopyalayabilirsin. Reklam/odul sonucunu degistirmez.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "101 Okey Plus",
            packageName = "net.peakgames.Yuzbir",
            targets = listOf(AppTarget(version = "17.8.0")),
        ),
    )
    extendWith("extensions/extension.mpe")

    execute {
        val logger = "Lapp/template/extension/okey101/OkeyDiagnostic;"

        // UI dialog/clipboard entry point. Method signature verified in v3.
        val activityClass = mutableClassDefBy("Lcom/unity3d/player/UnityPlayerActivity;")
        val resume = activityClass.methods.singleOrNull {
            it.name == "onResume" && it.returnType == "V" && it.parameters.isEmpty()
        } ?: throw PatchException("UnityPlayerActivity.onResume not found")
        resume.addInstructions(0, "invoke-static {p0}, ${logger}->onResume(Landroid/app/Activity;)V")

        val rc = mutableClassDefBy("Lcom/zynga/sdk/mobileads/RewardedController;")
        // All signatures below are based on the 17.8.0 classes10.dex method definitions.
        val rewardedHooks = listOf(
            Triple("show",
                listOf("Landroid/app/Activity;", "Ljava/lang/String;"),
                "invoke-static {}, ${logger}->showCalled()V"),
            Triple("notifyDelegatesLoadedAd",
                listOf("Lcom/zynga/sdk/mobileads/AdLifeCycleCallbackDetails;"),
                "invoke-static {}, ${logger}->loaded()V"),
            Triple("notifyDelegatesFailedToLoadAd",
                listOf("Lcom/zynga/sdk/mobileads/AdLifeCycleCallbackDetails;"),
                "invoke-static {p1}, ${logger}->loadFailed(Ljava/lang/Object;)V"),
            Triple("notifyDelegatesDisplayedAd",
                emptyList(),
                "invoke-static {}, ${logger}->displayed()V"),
            Triple("notifyDelegatesFailedToDisplayAd",
                listOf("Z", "Lcom/zynga/sdk/mobileads/AdLifeCycleCallbackDetails;"),
                "invoke-static {p2}, ${logger}->displayFailed(Ljava/lang/Object;)V"),
            Triple("notifyDelegatesDismissedAd",
                emptyList(),
                "invoke-static {}, ${logger}->dismissed()V"),
            Triple("onIncentivizedAdCredit",
                emptyList(),
                "invoke-static {}, ${logger}->adCreditEvent()V"),
        )
        for ((name, params, smali) in rewardedHooks) {
            val method = rc.methods.singleOrNull {
                it.name == name && it.returnType == "V" &&
                    it.parameters.map { parameter -> parameter.type } == params
            } ?: throw PatchException("RewardedController.${name}(${params.joinToString()}) missing")
            method.addInstructions(0, smali)
        }

        val unity = mutableClassDefBy("Lcom/zynga/sdk/mobileads/unity/UnityHelper;")
        val unityHooks = listOf(
            Triple("showRewardedAd",
                listOf("Lcom/zynga/sdk/mobileads/RewardedAd;", "Landroid/app/Activity;", "Ljava/lang/String;"),
                "invoke-static {}, ${logger}->requestedFromUnity()V"),
            Triple("validateCredit",
                listOf("Landroid/content/Context;", "Ljava/lang/String;"),
                "invoke-static {}, ${logger}->validateRequested()V"),
        )
        for ((name, params, smali) in unityHooks) {
            val method = unity.methods.singleOrNull {
                it.name == name && it.returnType == "V" &&
                    it.parameters.map { parameter -> parameter.type } == params
            } ?: throw PatchException("UnityHelper.${name} missing")
            method.addInstructions(0, smali)
        }

        val unityDelegate = mutableClassDefBy("Lcom/zynga/sdk/mobileads/unity/UnityAdsDelegate;")
        val processCredit = unityDelegate.methods.singleOrNull {
            it.name == "processCredit" && it.returnType == "V" &&
                it.parameters.size == 1 &&
                it.parameters[0].type == "Lcom/zynga/sdk/mobileads/model/IncentivizedCredit;"
        } ?: throw PatchException("UnityAdsDelegate.processCredit missing")
        processCredit.addInstructions(0, "invoke-static {}, ${logger}->creditProcessed()V")

        val remote = mutableClassDefBy("Lcom/zynga/sdk/mobileads/DefaultAdRemoteService;")
        val complete = remote.methods.singleOrNull {
            it.name == "completeActivity" && it.returnType == "V" &&
                it.parameters.map { parameter -> parameter.type } == listOf(
                    "Landroid/content/Context;",
                    "Lcom/zynga/sdk/mobileads/model/IncentivizedCredit;",
                    "Lcom/zynga/sdk/mobileads/adengine/CompleteActivityListener;",
                )
        } ?: throw PatchException("DefaultAdRemoteService.completeActivity missing")
        complete.addInstructions(0, "invoke-static {}, ${logger}->remoteCompleteRequested()V")

        val creditCallbacks = mutableClassDefBy("Lcom/zynga/sdk/mobileads/unity/UnityHelper\$20;")
        val success = creditCallbacks.methods.singleOrNull {
            it.name == "onCompleteActivitySuccess" && it.returnType == "V" &&
                it.parameters.map { parameter -> parameter.type } ==
                    listOf("Lcom/zynga/sdk/mobileads/model/IncentivizedReward;")
        } ?: throw PatchException("UnityHelper\$20 credit success callback missing")
        success.addInstructions(0, "invoke-static {}, ${logger}->validated()V")

        val failure = creditCallbacks.methods.singleOrNull {
            it.name == "onCompleteActivityFailure" && it.returnType == "V" &&
                it.parameters.map { parameter -> parameter.type } ==
                    listOf("Ljava/lang/String;", "Ljava/lang/String;")
        } ?: throw PatchException("UnityHelper\$20 credit failure callback missing")
        // p1 is reported as a code. Sanitize/limit to safe category characters.
        failure.addInstructions(0, "invoke-static {p1}, ${logger}->validationFailed(Ljava/lang/String;)V")

        val dap = mutableClassDefBy("Lcom/zynga/sdk/mobileads/DAPInterstitialAd;")
        val isAvailable = dap.methods.singleOrNull {
            it.name == "isAvailable" && it.returnType == "Z" && it.parameters.isEmpty()
        } ?: throw PatchException("DAPInterstitialAd.isAvailable missing")
        isAvailable.addInstructions(0, "invoke-static {}, ${logger}->interstitialCheck()V")
        // Intentionally DO NOT call returnEarly(false): tracing must leave original ads alone.
    }
}

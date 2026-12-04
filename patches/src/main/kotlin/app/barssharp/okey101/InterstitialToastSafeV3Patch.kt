package app.barssharp.okey101

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

/**
 * 101 Okey Plus 17.8.0 — v3 isolation test.
 *
 * The v2 DAPRewardedAd.show() probe was removed after the user observed
 * an ad-load failure. This patch NEVER modifies rewarded-ad methods, credits,
 * rewards, signatures, or backend network operations.
 *
 * Separate runtime Toasts verify the extension is loaded and signal when
 * the non-rewarded interstitial check itself is reached.
 *
 * The Toast is diagnostic, not proof that all interstitials are disabled.
 */
@Suppress("unused")
val okey101InterstitialToastSafeV3 = bytecodePatch(
    name = "101 Okey Plus — v3 Toast + zorunlu reklam testi",
    description = "Acılış Toast'u ve reklam kontrolü Toast'u; yalnızca ödülsüz DAPInterstitialAd kullanılabilirlik kararını false yapar. Ödüllü reklam koduna dokunmaz.",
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
        val activityClass = mutableClassDefBy("Lcom/unity3d/player/UnityPlayerActivity;")
        val resume = activityClass.methods.singleOrNull { method ->
            method.name == "onResume" && method.returnType == "V" && method.parameters.isEmpty()
        } ?: throw PatchException("UnityPlayerActivity.onResume missing, no injection applied")

        resume.addInstructions(
            0,
            "invoke-static {p0}, Lapp/template/extension/okey101/OkeyToast;->onResume(Landroid/app/Activity;)V",
        )

        val adClass = mutableClassDefBy("Lcom/zynga/sdk/mobileads/DAPInterstitialAd;")
        val available = adClass.methods.singleOrNull { method ->
            method.name == "isAvailable" && method.returnType == "Z" && method.parameters.isEmpty()
        } ?: throw PatchException("DAPInterstitialAd.isAvailable(): boolean missing, no injection applied")

        available.returnEarly(false)
        available.addInstruction(
            0,
            "invoke-static {}, Lapp/template/extension/okey101/OkeyToast;->onInterstitialCheck()V",
        )
    }
}

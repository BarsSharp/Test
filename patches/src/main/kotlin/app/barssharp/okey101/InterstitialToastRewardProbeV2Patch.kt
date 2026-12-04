package app.barssharp.okey101

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

/**
 * 101 Okey Plus 17.8.0 — opt-in, combined experiment v2.
 *
 * 1. Shows a one-shot Toast on Unity Activity resume (proves injection ran).
 * 2. Makes only DAP non-rewarded interstitial isAvailable() return false,
 *    with a second Toast when that exact check is called.
 * 3. Shows a one-shot Toast on DAPRewardedAd.show() to establish the
 *    rewarded path without changing its success callback or server credits.
 *
 * IMPORTANT: Rewarded ad claims are not forged, rewarded ads are not bypassed,
 * and this does not implement no-ad reward entitlement. No native IL2CPP code
 * or online server behavior is modified.
 */
@Suppress("unused")
val okey101ToastRewardProbeV2Patch = bytecodePatch(
    name = "101 Okey Plus — v2 Toast + reklam testi",
    description = "Acilsita Toast, zorunlu reklam kontrolu icin Toast ve engelleme, odullu reklam akisi icin tanisal Toast. Odulleri taklit etmez.",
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
        val resume = activityClass.methods.singleOrNull {
            it.name == "onResume" && it.returnType == "V" && it.parameters.isEmpty()
        } ?: throw PatchException("UnityPlayerActivity.onResume() missing in 17.8.0")
        // p0 is an Activity subtype. No temporary registers required.
        resume.addInstructions(
            0,
            "invoke-static {p0}, Lapp/template/extension/okey101/OkeyToast;->onResume(Landroid/app/Activity;)V",
        )

        val interstitialClass = mutableClassDefBy("Lcom/zynga/sdk/mobileads/DAPInterstitialAd;")
        val interstitialAvailable = interstitialClass.methods.singleOrNull {
            it.name == "isAvailable" && it.returnType == "Z" && it.parameters.isEmpty()
        } ?: throw PatchException("DAPInterstitialAd.isAvailable(): boolean missing in 17.8.0")

        // Apply the original v1 availability change, then prepend diagnostics
        // so the check can be distinguished from merely seeing no random ad.
        interstitialAvailable.returnEarly(false)
        interstitialAvailable.addInstruction(
            0,
            "invoke-static {}, Lapp/template/extension/okey101/OkeyToast;->onInterstitialCheck()V",
        )

        val rewardedClass = mutableClassDefBy("Lcom/zynga/sdk/mobileads/DAPRewardedAd;")
        val rewardedShow = rewardedClass.methods.singleOrNull {
            it.name == "show" && it.returnType == "V" &&
                it.parameters.size == 2 &&
                it.parameters[0].type == "Landroid/app/Activity;" &&
                it.parameters[1].type == "Ljava/lang/String;"
        } ?: throw PatchException("DAPRewardedAd.show(Activity,String) missing in 17.8.0")
        // Observe entry only; do not mutate callbacks, rewards, signatures, or claims.
        rewardedShow.addInstructions(
            0,
            "invoke-static {p1}, Lapp/template/extension/okey101/OkeyToast;->onRewardedShow(Landroid/app/Activity;)V",
        )
    }
}

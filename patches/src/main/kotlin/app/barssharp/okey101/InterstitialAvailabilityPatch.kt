package app.barssharp.okey101

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

/**
 * Trial 1 — Non-rewarded interstitial availability in 101 Okey Plus 17.8.0.
 *
 * Only touches the Zynga DAPInterstitialAd controller. Does not alter
 * DAPRewardedAd, rewards, ad-credit verification, purchases, or native IL2CPP.
 *
 * This is an experimental patch: it only covers the DAP interstitial path.
 * If the game uses a different path, a full-screen ad may still appear.
 */
@Suppress("unused")
val okey101InterstitialAvailabilityTrialPatch = bytecodePatch(
    name = "101 Okey Plus — Non-rewarded interstitial test",
    description = "Experimental: mark Zynga DAP non-rewarded interstitial ads as unavailable. Does not change rewarded ads or reward claims.",
    default = false,
) {
    compatibleWith(Compatibility(
        name = "101 Okey Plus",
        packageName = "net.peakgames.Yuzbir",
        targets = listOf(AppTarget(version = "17.8.0")),
    ))

    execute {
        val klass = mutableClassDefBy("Lcom/zynga/sdk/mobileads/DAPInterstitialAd;")
        val method = klass.methods.singleOrNull { method ->
            method.name == "isAvailable" &&
                method.returnType == "Z" &&
                method.parameters.isEmpty()
        } ?: throw PatchException(
            "DAPInterstitialAd.isAvailable(): boolean was not found. " +
                "This patch targets 101 Okey Plus 17.8.0."
        )

        method.returnEarly(false)
    }
}

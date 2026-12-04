package app.barssharp.okey101

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

/**
 * v5: single hook in UnityPlayerActivity.onResume.
 * No patches to any ad/network/reward/credit method.
 *
 * The on-screen diagnostic button optionally calls three existing,
 * verified Java SDK methods: UnityHelper.isStarted(),
 * getAdsNetworkInfo() (allowlisted summary), showMediationDebugger().
 */
@Suppress("unused")
val okey101SdkInspectorV5Patch = bytecodePatch(
    name = "101 Okey Plus — v5 SDK tanilama butonu",
    description = "ADB gerekmeden oyunda 101 TEST butonu: SDK started, mediator ve SDK'nin kendi reklam agi debugger'i. Reklam/odul metodlarini degistirmez.",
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
            "invoke-static {p0}, Lapp/template/extension/okey101/OkeySdkInspector;->onResume(Landroid/app/Activity;)V",
        )
    }
}

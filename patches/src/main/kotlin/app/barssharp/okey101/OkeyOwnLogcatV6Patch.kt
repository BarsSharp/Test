package app.barssharp.okey101

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

/**
 * v6: read-only, own-process Android logcat capture.
 *
 * One UnityPlayerActivity.onResume hook, no ad SDK / billing / rewarded
 * validation / native IL2CPP modifications. The injected extension only
 * reads this app's own process logs, categorizes ad errors and offers a
 * "101 LOG" UI to copy sanitized results without ADB.
 */
@Suppress("unused")
val okey101OwnLogcatV6Patch = bytecodePatch(
    name = "101 Okey Plus — v6 Reklam hata kaydi",
    description = "ADB olmadan kendi uygulama loglarinda reklam hatalarini ara. 101 LOG butonuyla kimliksiz kaydi kopyala. Reklam/odul koduna dokunmaz.",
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
        val unity = mutableClassDefBy("Lcom/unity3d/player/UnityPlayerActivity;")
        val resume = unity.methods.singleOrNull { method ->
            method.name == "onResume" && method.returnType == "V" && method.parameters.isEmpty()
        } ?: throw PatchException("UnityPlayerActivity.onResume() missing")
        resume.addInstructions(
            0,
            "invoke-static {p0}, Lapp/template/extension/okey101/OkeySdkInspector;->onResume(Landroid/app/Activity;)V",
        )
    }
}

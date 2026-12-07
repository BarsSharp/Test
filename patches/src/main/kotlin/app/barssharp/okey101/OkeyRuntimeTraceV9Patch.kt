package app.barssharp.okey101

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patcher.patch.bytecodePatch
import java.io.FileInputStream
import java.security.MessageDigest

/** Read-only dynamic IL2CPP instrumentation bootstrap. Never patches ad decisions. */
private object V9Resources
private const val GAME_SO = "lib/arm64-v8a/libil2cpp.so"
private const val GADGET_SO = "lib/arm64-v8a/libfrida-gadget.so"
private const val GADGET_CFG = "lib/arm64-v8a/libfrida-gadget.config.so"
private const val SOURCE_SHA =
    "76fef271f558d99f75d72e5d48f29f05d3e916240ded9ee04615c6fc015089c9"

private fun sha(file: java.io.File): String {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { stream ->
        val buf = ByteArray(128 * 1024)
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    val symbols = "0123456789abcdef"
    return buildString(64) {
        for (byte in md.digest()) {
            val n = byte.toInt() and 0xff
            append(symbols[n ushr 4])
            append(symbols[n and 0x0f])
        }
    }
}

@Suppress("unused")
val okey101TraceV9NativeInstall = rawResourcePatch(
    name = "101 Okey Plus — v9 tanilama kutuphanesi (bagimlilik)",
    description = "Frida Gadget ARM64 tanilama kutuphanesini ve 127.0.0.1 konfigurasyonunu ekler; libil2cpp.so'yu DEGISTIRMEZ.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "101 Okey Plus",
            packageName = "net.peakgames.Yuzbir",
            targets = listOf(AppTarget(version = "17.8.0")),
        ),
    )
    execute {
        val original = get(GAME_SO, true)
        if (!original.isFile || original.length() != 118605432L || sha(original) != SOURCE_SHA) {
            throw PatchException("Beklenen orijinal 17.8.0 ARM64 libil2cpp.so bulunamadi veya SHA256 degismis.")
        }
        for (name in listOf("frida-gadget.so", "frida-gadget.config.so")) {
            val src = V9Resources::class.java.getResourceAsStream("/okey101/$name")
                ?: throw PatchException("MPP icerisindeki $name bulunamadi; kuruluma dokunulmadi.")
            val relative = if (name.endsWith(".config.so")) GADGET_CFG else GADGET_SO
            val destination = get(relative, true)
            destination.parentFile?.mkdirs()
            src.use { source -> destination.outputStream().use { output -> source.copyTo(output) } }
            if (destination.length() < 64L) {
                throw PatchException("$name yazma/dogrulama basarisiz!")
            }
        }
    }
}

@Suppress("unused")
val okey101TraceV9 = bytecodePatch(
    name = "101 Okey Plus — v9 IL2CPP CANLI reklam/odul izi",
    description = "Reklam/odul davranisini degistirmez. Native sinyal izleyici kurar; PC ADB ve Frida ile kod yolu canli incelenir.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "101 Okey Plus",
            packageName = "net.peakgames.Yuzbir",
            targets = listOf(AppTarget(version = "17.8.0")),
        ),
    )
    dependsOn(okey101TraceV9NativeInstall)
    extendWith("extensions/extension.mpe")
    execute {
        val activityClass = mutableClassDefBy("Lcom/unity3d/player/UnityPlayerActivity;")
        val resume = activityClass.methods.singleOrNull { method ->
            method.name == "onResume" && method.returnType == "V" && method.parameters.isEmpty()
        } ?: throw PatchException("UnityPlayerActivity.onResume bulunamadi, hicbir sey degistirilmedi.")
        resume.addInstructions(
            0,
            "invoke-static {p0}, Lapp/template/extension/okey101/OkeyV9Loader;->onResume(Landroid/app/Activity;)V",
        )
    }
}

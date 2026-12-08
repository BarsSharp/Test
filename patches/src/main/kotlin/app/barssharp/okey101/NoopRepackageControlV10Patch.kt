package app.barssharp.okey101

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * v10 NEGATIVE CONTROL for isolating Morphe repackage/sign effects.
 *
 * The patch performs READ-ONLY verification of original arm64 libil2cpp.so.
 * It does NOT patch native bytes, DEX, resources, manifest, ad decisions,
 * reward callbacks, app identity, or server/network behavior.
 *
 * The Morphe Manager / desktop packaging and signature effects are
 * intentionally outside this patch and are the subject of the test.
 * Only compatible with exact original 101 Okey Plus 17.8.0 ARM64 split.
 */
private const val CONTROL_SO = "lib/arm64-v8a/libil2cpp.so"
private const val CONTROL_SIZE = 118605432L
private const val CONTROL_SHA256 =
    "76fef271f558d99f75d72e5d48f29f05d3e916240ded9ee04615c6fc015089c9"

private fun controlSha256(file: java.io.File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
        val buffer = ByteArray(128 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) digest.update(buffer, 0, read)
        }
    }
    val chars = "0123456789abcdef".toCharArray()
    val hex = CharArray(64)
    digest.digest().forEachIndexed { index, value ->
        val b = value.toInt() and 0xff
        hex[2 * index] = chars[b ushr 4]
        hex[2 * index + 1] = chars[b and 15]
    }
    return String(hex)
}

@Suppress("unused")
val okey101NoopRepackageControlV10 = rawResourcePatch(
    name = "101 Okey Plus — v10 DEGISIKLIKSIZ paketleme kontrolu",
    description = "Oyun kodunu veya reklamlari degistirmez. Sadece 17.8.0 orijinal arm64 kutuphane SHA-256 dogrular. Morphe yeniden paketleme/imzalama etkisini karsilastirmak icindir.",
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
        val library = get(CONTROL_SO, true)
        if (!library.isFile || library.length() != CONTROL_SIZE) {
            throw PatchException("v10 kontrol: orijinal ARM64 libil2cpp.so yok ya da boyutu degisik; APK yazilmiyor.")
        }
        val actual = controlSha256(library)
        if (actual != CONTROL_SHA256) {
            throw PatchException(
                "v10 kontrol: libil2cpp.so SHA-256 eslesmedi: $actual. " +
                "Bu patch sadece orijinal degistirilmemis 17.8.0 ARM64 surumunu destekler."
            )
        }
        // INTENTIONALLY NO WRITES, NO HOOKS AND NO BEHAVIORAL MODIFICATIONS.
    }
}

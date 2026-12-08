package app.barssharp.okey101

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * v11 EXPERIMENT: Non-rewarded interstitial/prestitial availability only.
 *
 * The v10 control was observed by the user to play a rewarded video and
 * credit a legitimate reward. This experimental variant changes only five
 * GAME-NATIVE boolean decisions affecting forced interstitial/prestitial
 * advertising. RewardedAdObject, ShowRewardedAdCommand, rewarded promo,
 * WatchAndEarn, credit validation and all Java/Dex classes are untouched.
 *
 * Tested only for original 17.8.0 ARM64 libil2cpp.so. Uses full source hash
 * and all five original prologues before writing a single byte. It does NOT
 * fake reward events and is NOT evidence that all forced ad routes are gone.
 */
private const val GAME_SO = "lib/arm64-v8a/libil2cpp.so"
private const val GAME_SIZE = 118605432L
private const val GAME_SHA256 =
    "76fef271f558d99f75d72e5d48f29f05d3e916240ded9ee04615c6fc015089c9"

private data class Gate(val name: String, val offset: Long, val original: ByteArray)

private val FORCED_AD_GATES = listOf(
    Gate(
        "InterstitialsController.ShouldShowInterstitial",
        0x0383FBCCL,
        byteArrayOf(0xFE.toByte(), 0x0F, 0x1E, 0xF8.toByte(), 0xF4.toByte(), 0x4F, 0x01, 0xA9.toByte()),
    ),
    Gate(
        "ZadeService.IsInterstitialAdReady",
        0x038742DCL,
        byteArrayOf(0xFE.toByte(), 0x4F, 0xBF.toByte(), 0xA9.toByte(), 0x08, 0x60, 0x41, 0x39),
    ),
    Gate(
        "PrestitialAdManager.IsAdAvailable",
        0x0386E2D4L,
        byteArrayOf(0xFE.toByte(), 0x4F, 0xBF.toByte(), 0xA9.toByte(), 0xF3.toByte(), 0x03, 0x00, 0xAA.toByte()),
    ),
    Gate(
        "ZADEManager.IsInterstitialAdAvailable",
        0x031F00DCL,
        byteArrayOf(0xFE.toByte(), 0x0F, 0x1E, 0xF8.toByte(), 0xF4.toByte(), 0x4F, 0x01, 0xA9.toByte()),
    ),
    Gate(
        "ZADEManager.IsPrestitialAdAvailable",
        0x031F0634L,
        byteArrayOf(0xFE.toByte(), 0x0F, 0x1E, 0xF8.toByte(), 0xF4.toByte(), 0x4F, 0x01, 0xA9.toByte()),
    ),
)

private val RETURN_FALSE = byteArrayOf(
    0xE0.toByte(), 0x03, 0x1F, 0x2A,  // mov w0, wzr
    0xC0.toByte(), 0x03, 0x5F, 0xD6.toByte(), // ret
)

private fun fileSha256V11(file: java.io.File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
        val buffer = ByteArray(128 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) digest.update(buffer, 0, read)
        }
    }
    val alphabet = "0123456789abcdef".toCharArray()
    val hex = CharArray(64)
    digest.digest().forEachIndexed { index, value ->
        val unsigned = value.toInt() and 0xff
        hex[index * 2] = alphabet[unsigned ushr 4]
        hex[index * 2 + 1] = alphabet[unsigned and 15]
    }
    return String(hex)
}

@Suppress("unused")
val okey101ForcedOnlyV11 = rawResourcePatch(
    name = "101 Okey Plus — v11 SADECE zorunlu reklam uygunlugu",
    description = "17.8.0 ARM64: 5 native interstitial/prestitial uygunluk kontrolunu false yapar. Odullu video, odul veya sunucu dogrulama koduna dokunmaz. DENEYSEL.",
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
        val library = get(GAME_SO, true)
        if (!library.isFile || library.length() != GAME_SIZE) {
            throw PatchException("Orijinal 17.8.0 ARM64 libil2cpp.so bulunamadi/boyutu farkli.")
        }
        val actualHash = fileSha256V11(library)
        if (actualHash != GAME_SHA256) {
            throw PatchException("Orijinal kutuphane SHA-256 uyusmuyor: $actualHash. Degistirilmedi.")
        }

        RandomAccessFile(library, "rw").use { elf ->
            // Preflight ALL sites first. Abort before any modification on mismatch.
            for (gate in FORCED_AD_GATES) {
                elf.seek(gate.offset)
                val bytes = ByteArray(gate.original.size)
                elf.readFully(bytes)
                if (!bytes.contentEquals(gate.original)) {
                    throw PatchException("v11 site mismatch: ${gate.name}; library unchanged.")
                }
            }

            // Only 5 * 8 native bytes are modified.
            for (gate in FORCED_AD_GATES) {
                elf.seek(gate.offset)
                elf.write(RETURN_FALSE)
            }

            for (gate in FORCED_AD_GATES) {
                elf.seek(gate.offset)
                val bytes = ByteArray(RETURN_FALSE.size)
                elf.readFully(bytes)
                if (!bytes.contentEquals(RETURN_FALSE)) {
                    throw PatchException("v11 verification failed: ${gate.name}")
                }
            }
        }
    }
}

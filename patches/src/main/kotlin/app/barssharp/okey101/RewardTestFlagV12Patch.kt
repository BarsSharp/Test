package app.barssharp.okey101

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * v12 experimental CLIENT-ONLY reward test-flow.
 *
 * Original game v17.8.0 IL2CPP explicitly implements an internal
 * SkipRewardedAdsForTest feature. Two sites in AdManager read the
 * instance byte at +0x91; force only those boolean reads to true:
 *
 * 1. IsRewardedVideoReady() 0x0386E700 (offset 0x0386A700)
 *    ldrb w8,[x0,#0x91] => mov w8,#1
 * 2. AdManager.<ShowRewardedVideo>d__54.MoveNext() 0x038708EC
 *    (offset 0x0386C8EC) ldrb w9,[x20,#0x91] => mov w9,#1
 *
 * In the original code, the latter branch yields RewardedAdResult.Rewarded=3
 * in the existing test-only path after a brief task/delay. No rewards
 * are injected into network responses. This may fail server validation
 * and is NOT proof that the user's account receives any chips.
 *
 * No Java/DEX, SDK validation, signatures, backend, campaign verification,
 * forced-interstitial gates, or in-house promo code are modified.
 * For a test account only: game rules and account restrictions may apply.
 */
private const val LIBRARY_PATH_V12 = "lib/arm64-v8a/libil2cpp.so"
private const val LENGTH_V12 = 118605432L
private const val ORIGINAL_SHA256_V12 =
    "76fef271f558d99f75d72e5d48f29f05d3e916240ded9ee04615c6fc015089c9"

private class SiteV12(
    val rva: Long,
    val offset: Long,
    val expected: ByteArray,
    val patched: ByteArray,
)

private val SITES_V12 = arrayOf(
    SiteV12(
        0x0386E700L, 0x0386A700L,
        byteArrayOf(0x08, 0x44, 0x42, 0x39),
        byteArrayOf(0x28, 0x00, 0x80.toByte(), 0x52),
    ),
    SiteV12(
        0x038708ECL, 0x0386C8ECL,
        byteArrayOf(0x89.toByte(), 0x46, 0x42, 0x39),
        byteArrayOf(0x29, 0x00, 0x80.toByte(), 0x52),
    ),
)

private fun fileSha256V12(file: java.io.File): String {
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
        val b = value.toInt() and 0xff
        hex[2 * index] = alphabet[b ushr 4]
        hex[2 * index + 1] = alphabet[b and 15]
    }
    return String(hex)
}

@Suppress("unused")
val okey101RewardTestFlagV12 = rawResourcePatch(
    name = "101 Okey Plus — v12 odullu video TEST yolu",
    description = "17.8.0 ARM64: oyunun kendi SkipRewardedAdsForTest iki kontrol noktasini acik kabul eder. SADECE yerel test sonucu; sunucu odulu garanti edilmez. Deneysel.",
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
        val library = get(LIBRARY_PATH_V12, true)
        if (!library.isFile || library.length() != LENGTH_V12) {
            throw PatchException("Orijinal 17.8.0 ARM64 libil2cpp.so yok/boyutu farkli.")
        }
        val actual = fileSha256V12(library)
        if (actual != ORIGINAL_SHA256_V12) {
            throw PatchException("Orijinal SHA-256 tutmuyor: $actual. Dosyaya dokunulmadi.")
        }
        RandomAccessFile(library, "rw").use { file ->
            for (s in SITES_V12) {
                if (s.offset != s.rva - 0x4000L) {
                    throw PatchException("v12 RVA->offset hatali; durduruldu.")
                }
                file.seek(s.offset)
                val bytes = ByteArray(4)
                file.readFully(bytes)
                if (!bytes.contentEquals(s.expected)) {
                    throw PatchException("v12 ARM64 girisi farkli: RVA=0x${java.lang.Long.toHexString(s.rva)}; durduruldu.")
                }
            }
            for (s in SITES_V12) {
                file.seek(s.offset)
                file.write(s.patched)
            }
            for (s in SITES_V12) {
                file.seek(s.offset)
                val bytes = ByteArray(4)
                file.readFully(bytes)
                if (!bytes.contentEquals(s.patched)) {
                    throw PatchException("v12 yazma dogrulamasi hatali; RVA=0x${java.lang.Long.toHexString(s.rva)}")
                }
            }
        }
    }
}

package app.barssharp.okey101

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * 101 Okey Plus 17.8.0: IL2CPP native forced-interstitial decision.
 *
 * Source: user-provided original arm64 XAPK and v39 Il2CppDumper analysis.
 *
 * Original C# method:
 * Okey101Plus.Core.Campaigns.InterstitialsController.ShouldShowInterstitial()
 * RVA 0x03843BCC, ELF physical file offset 0x0383FBCC.
 *
 * Original AArch64: str x30,[sp,#-0x20]!; stp x20,x19,[sp,#0x10].
 * Replacement:     mov w0,wzr; ret    (boolean false).
 *
 * A caller was verified: ShouldShowAd() calls this method at 0x03842268,
 * tests the returned boolean and writes the result at instance offset +0x120.
 *
 * Fails closed for any source library mismatch. No rewarded ad, reward claim,
 * credit validation, network request, signature or purchase methods touched.
 *
 * NOTE: Applies to THIS game-specific native interstitial decision only.
 * It cannot suppress ads shown through independent Unity or Java paths.
 */
private const val GAME_LIBRARY = "lib/arm64-v8a/libil2cpp.so"
private const val EXPECTED_BYTES = 118605432L
private const val EXPECTED_SOURCE_SHA256 =
    "76fef271f558d99f75d72e5d48f29f05d3e916240ded9ee04615c6fc015089c9"
private const val NATIVE_FILE_OFFSET = 0x0383FBCCL

private val EXPECTED_PROLOGUE = byteArrayOf(
    0xFE.toByte(), 0x0F, 0x1E, 0xF8.toByte(),
    0xF4.toByte(), 0x4F, 0x01, 0xA9.toByte(),
)

private val ALWAYS_FALSE = byteArrayOf(
    0xE0.toByte(), 0x03, 0x1F, 0x2A,
    0xC0.toByte(), 0x03, 0x5F, 0xD6.toByte(),
)

private fun fileSha256(file: java.io.File): String {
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
    val result = CharArray(64)
    digest.digest().forEachIndexed { index, value ->
        val b = value.toInt() and 0xff
        result[index * 2] = chars[b ushr 4]
        result[index * 2 + 1] = chars[b and 0x0f]
    }
    return String(result)
}

@Suppress("unused")
val okey101NativeInterstitialDecisionV7Patch = rawResourcePatch(
    name = "101 Okey Plus — v7 IL2CPP zorunlu reklam karari",
    description = "17.8.0 arm64 libil2cpp.so icindeki oyun-karar fonksiyonunu false yapar. Imza ve 8 bayt kontrolu olmadan yazmaz. Odullu reklamlara ve odul dogrulamasina dokunmaz.",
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
        val library = get(GAME_LIBRARY, true)
        if (!library.isFile) {
            throw PatchException(
                "Arm64 IL2CPP kutuphanesi bulunamadi: $GAME_LIBRARY. " +
                "17.8.0 arm64 XAPK / split APK kullan."
            )
        }
        if (library.length() != EXPECTED_BYTES) {
            throw PatchException(
                "libil2cpp.so boyutu farkli: ${library.length()}, beklenen $EXPECTED_BYTES. " +
                "Bilinmeyen surum degistirilmeyecek."
            )
        }

        // Hash over the entire input, streamed to keep manager RAM use low.
        val sourceSha256 = fileSha256(library)
        if (sourceSha256 != EXPECTED_SOURCE_SHA256) {
            throw PatchException(
                "libil2cpp.so SHA-256 eslesmedi: $sourceSha256. " +
                "Yalnizca orijinal 101 Okey Plus 17.8.0 arm64 kutuphanesi destekli."
            )
        }

        RandomAccessFile(library, "rw").use { elf ->
            // The SHA guard above pins this virtual-address -> file-offset mapping.
            // Abort if the expected function prologue is not present.
            elf.seek(NATIVE_FILE_OFFSET)
            val actual = ByteArray(EXPECTED_PROLOGUE.size)
            elf.readFully(actual)
            if (!actual.contentEquals(EXPECTED_PROLOGUE)) {
                throw PatchException(
                    "ShouldShowInterstitial() ARM64 orijinal girisi eslesmedi; " +
                    "dosya degistirilmeyecek."
                )
            }

            elf.seek(NATIVE_FILE_OFFSET)
            elf.write(ALWAYS_FALSE)

            elf.seek(NATIVE_FILE_OFFSET)
            val verify = ByteArray(ALWAYS_FALSE.size)
            elf.readFully(verify)
            if (!verify.contentEquals(ALWAYS_FALSE)) {
                throw PatchException("Native patch yazma dogrulamasi basarisiz!")
            }
        }
    }
}

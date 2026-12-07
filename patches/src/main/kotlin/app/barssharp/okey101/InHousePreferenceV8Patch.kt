package app.barssharp.okey101

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.rawResourcePatch
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * 101 Okey Plus 17.8.0 ARM64, game-owned rewarded promo preference.
 * Evidence (Unity IL2CPP metadata v39 / verified ARM64):
 * 0x03796E90 invokes _rewardedPromoService.IsAdAvailable(); result is
 * masked into first Boolean argument (w1) at 0x03796EA0.
 * 0x03796EB4 calls ShowRewardedAdCommand.ShouldShowInHouseAd().
 * Original function also gates by display-order and revenue criteria.
 * This narrow edit returns ONLY the existing IRewardedPromoService
 * availability Boolean. If no real promo exists, the regular ZADE path
 * remains available and no fake Rewarded result is created.
 *
 * Method RVA 0x037971B8, ELF file offset 0x037931B8:
 * original 8 bytes e8 0f 1b fc fe 67 01 a9
 * edited   8 bytes e0 03 01 2a c0 03 5f d6: mov w0,w1; ret.
 *
 * No reward credit, WatchAndEarn validation, billing, SDK, or server
 * modification. Full unpatched SHA256 + prologue are mandatory.
 * The patch intentionally DOES NOT skip or auto-complete a promo video.
 * Device/runtime effectiveness remains unverified until tested.
 */
private const val GAME_LIBRARY = "lib/arm64-v8a/libil2cpp.so"
private const val EXPECTED_BYTES = 118605432L
private const val EXPECTED_SOURCE_SHA256 =
    "76fef271f558d99f75d72e5d48f29f05d3e916240ded9ee04615c6fc015089c9"
private const val NATIVE_FILE_OFFSET = 0x037931B8L

private val EXPECTED_PROLOGUE = byteArrayOf(
    0xE8.toByte(), 0x0F, 0x1B, 0xFC.toByte(),
    0xFE.toByte(), 0x67, 0x01, 0xA9.toByte(),
)

private val PREFER_AVAILABLE_INHOUSE = byteArrayOf(
    0xE0.toByte(), 0x03, 0x01, 0x2A,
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
val okey101InHousePreferenceV8Patch = rawResourcePatch(
    name = "101 Okey Plus — v8 mevcut oyun ici promosyonu tercih et",
    description = "Gercek oyun ici promosyon mevcutsa onu normal odullu reklama tercih eder. Gercek video ve sunucu dogrulamasi korunur. Baska kutuphane hashinde hata verir.",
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
                    "ShouldShowInHouseAd() ARM64 orijinal girisi eslesmedi; " +
                    "dosya degistirilmeyecek."
                )
            }

            elf.seek(NATIVE_FILE_OFFSET)
            elf.write(PREFER_AVAILABLE_INHOUSE)

            elf.seek(NATIVE_FILE_OFFSET)
            val verify = ByteArray(PREFER_AVAILABLE_INHOUSE.size)
            elf.readFully(verify)
            if (!verify.contentEquals(PREFER_AVAILABLE_INHOUSE)) {
                throw PatchException("Native patch yazma dogrulamasi basarisiz!")
            }
        }
    }
}

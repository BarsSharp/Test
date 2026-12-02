/*
 * Connected2.me v3.397 — filter UI & transport diagnostics.
 * Shows which shuffle path is called and HTTP response code in a short Toast.
 * No accounts, receipts, token values, or response bodies are read or changed.
 */
package app.template.patches.connected2

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val FILTER_CLASS = "Lcom/connected2/ozzy/c2m/screen/filter/D;"
private const val SHUFFLE_CALLBACK = "Lcom/connected2/ozzy/c2m/screen/main/shuffle/g\$i;"
private const val SHUFFLE_FRAGMENT = "Lcom/connected2/ozzy/c2m/screen/main/shuffle/g;"

private object C2FilterApplyFingerprint : Fingerprint(
    definingClass = FILTER_CLASS,
    name = "o3",
    returnType = "V",
    parameters = emptyList(),
)

private object C2ShuffleResponseFingerprint : Fingerprint(
    definingClass = SHUFFLE_CALLBACK,
    name = "onResponse",
    returnType = "V",
    parameters = listOf("Lretrofit2/Call;", "Lretrofit2/Response;"),
)

private object C2ShuffleFailureFingerprint : Fingerprint(
    definingClass = SHUFFLE_CALLBACK,
    name = "onFailure",
    returnType = "V",
    parameters = listOf("Lretrofit2/Call;", "Ljava/lang/Throwable;"),
)

@Suppress("unused")
val c2FilterUiTestPatch = bytecodePatch(
    name = "Connected2.me — Filter UI + HTTP probe v2",
    description = "Tests the local filter UI and shows shuffle endpoint / HTTP status. No server entitlement spoofing.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "Connected2.me",
            packageName = "com.connected2.ozzy.c2m",
            targets = listOf(AppTarget(version = "3.397")),
        ),
    )
    execute {
        val filter = C2FilterApplyFingerprint.method
        val call = filter.getInstruction<ReferenceInstruction>(0)
        val ref = call.reference as? MethodReference
            ?: throw PatchException("C2: instruction 0 is not a method reference")
        if (
            call.opcode != Opcode.INVOKE_STATIC ||
            ref.definingClass != "Lcom/connected2/ozzy/c2m/util/SharedPrefUtils;" ||
            ref.name != "getPlusAccount" ||
            ref.returnType != "Z" ||
            ref.parameterTypes.isNotEmpty()
        ) throw PatchException("C2: unexpected Plus read method; refusing patch")

        val result = filter.getInstruction<OneRegisterInstruction>(1)
        val branch = filter.getInstruction<OneRegisterInstruction>(2)
        if (
            result.opcode != Opcode.MOVE_RESULT ||
            branch.opcode != Opcode.IF_NEZ ||
            result.registerA != branch.registerA ||
            result.registerA > 15
        ) throw PatchException("C2: unexpected Plus branch; refusing patch")

        // UI gate only; not account entitlement or network request mutation.
        filter.replaceInstruction(1, "const/4 v${result.registerA}, 0x1")

        // onResponse() has 5 registers (v0, v1, p0, p1, p2). The Call
        // parameter p1 is unused by its original code. Use v0/v1/p1 as
        // temporary variables, and do not touch p0 or p2.
        // Show only the path and HTTP status, never URL query or auth headers.
        val response = C2ShuffleResponseFingerprint.method
        if (
            response.getInstruction<Instruction>(0).opcode != Opcode.INVOKE_VIRTUAL ||
            response.getInstruction<Instruction>(1).opcode != Opcode.MOVE_RESULT
        ) throw PatchException("C2: shuffle response callback changed")
        response.addInstructions(
            0,
            """
                invoke-interface {p1}, Lretrofit2/Call;->request()Lokhttp3/Request;
                move-result-object v0
                invoke-virtual {v0}, Lokhttp3/Request;->url()Lokhttp3/HttpUrl;
                move-result-object v0
                invoke-virtual {v0}, Lokhttp3/HttpUrl;->encodedPath()Ljava/lang/String;
                move-result-object v0
                invoke-virtual {p2}, Lretrofit2/Response;->code()I
                move-result v1
                invoke-static {v1}, Ljava/lang/String;->valueOf(I)Ljava/lang/String;
                move-result-object v1
                const-string p1, " HTTP "
                invoke-virtual {v0, p1}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v0
                invoke-virtual {v0, v1}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                iget-object v0, p0, $SHUFFLE_CALLBACK->a:$SHUFFLE_FRAGMENT
                invoke-virtual {v0}, Landroidx/fragment/app/Fragment;->L1()Landroidx/fragment/app/r;
                move-result-object v0
                const/4 p1, 0x0
                invoke-static {v0, v1, p1}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;
                move-result-object v0
                invoke-virtual {v0}, Landroid/widget/Toast;->show()V
            """.trimIndent(),
        )

        // Network errors have no HTTP status. The app already calls
        // SharedPrefUtils.removeFilter() in onFailure(). Surface that fact.
        // The original method has exactly nine instructions, ending in return.
        val failure = C2ShuffleFailureFingerprint.method
        if (failure.getInstruction<Instruction>(8).opcode != Opcode.RETURN_VOID)
            throw PatchException("C2: onFailure layout changed")
        failure.addInstructions(
            8,
            """
                iget-object p1, p0, $SHUFFLE_CALLBACK->a:$SHUFFLE_FRAGMENT
                invoke-virtual {p1}, Landroidx/fragment/app/Fragment;->L1()Landroidx/fragment/app/r;
                move-result-object p1
                const-string p2, "C2 Shuffle: baglanti hatasi; filtre temizlendi"
                const/4 p0, 0x0
                invoke-static {p1, p2, p0}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;
                move-result-object p0
                invoke-virtual {p0}, Landroid/widget/Toast;->show()V
            """.trimIndent(),
        )
    }
}

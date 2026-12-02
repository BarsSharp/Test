/*
 * Connected2.me v3.397 — local filter screen test.
 * Only bypasses the filter-apply screen's local Plus decision; it does not
 * alter the account, purchase validation, API tokens, or remote entitlement.
 * Exact method and its first three opcodes were verified against the clean
 * 3.397 base.apk classes.dex supplied by the user.
 */
package app.template.patches.connected2

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private object C2FilterApplyFingerprint : Fingerprint(
    definingClass = "Lcom/connected2/ozzy/c2m/screen/filter/D;",
    name = "o3",
    returnType = "V",
    parameters = emptyList(),
)

@Suppress("unused")
val c2FilterUiTestPatch = bytecodePatch(
    name = "Connected2.me — Filter UI probe",
    description = "Tests the existing filter apply UI. Does not grant Plus or alter server-side authentication.",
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
        val method = C2FilterApplyFingerprint.method
        val call = method.getInstruction<ReferenceInstruction>(0)
        val ref = call.reference as? MethodReference
            ?: throw PatchException("C2: instruction 0 is not a method reference")
        if (
            call.opcode != Opcode.INVOKE_STATIC ||
            ref.definingClass != "Lcom/connected2/ozzy/c2m/util/SharedPrefUtils;" ||
            ref.name != "getPlusAccount" ||
            ref.returnType != "Z" ||
            ref.parameterTypes.isNotEmpty()
        ) throw PatchException("C2: Plus read method mismatch. Refusing unsafe patch.")

        val result = method.getInstruction<OneRegisterInstruction>(1)
        val branch = method.getInstruction<OneRegisterInstruction>(2)
        if (
            result.opcode != Opcode.MOVE_RESULT ||
            branch.opcode != Opcode.IF_NEZ ||
            result.registerA != branch.registerA ||
            result.registerA > 15
        ) throw PatchException("C2: unexpected Plus branch. Refusing unsafe patch.")

        // Single instruction replacement at the exact local UI gate.
        method.replaceInstruction(1, "const/4 v${result.registerA}, 0x1")
    }
}

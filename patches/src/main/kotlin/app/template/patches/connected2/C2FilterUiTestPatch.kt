/*
 * Connected2.me v3.397 — normal/filtered shuffle A/B diagnostics.
 * Intentionally does not modify account state, API calls, receipts, nor
 * server side membership checks. Never logs auth tokens or full URLs.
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

private const val CALLBACK = "Lcom/connected2/ozzy/c2m/screen/main/shuffle/g\$i;"
private const val FRAGMENT = "Lcom/connected2/ozzy/c2m/screen/main/shuffle/g;"

private object FilterApply : Fingerprint(
    definingClass = "Lcom/connected2/ozzy/c2m/screen/filter/D;",
    name = "o3", returnType = "V", parameters = emptyList(),
)
private object ShuffleResponse : Fingerprint(
    definingClass = CALLBACK,
    name = "onResponse", returnType = "V",
    parameters = listOf("Lretrofit2/Call;", "Lretrofit2/Response;"),
)
private object ShuffleFailure : Fingerprint(
    definingClass = CALLBACK,
    name = "onFailure", returnType = "V",
    parameters = listOf("Lretrofit2/Call;", "Ljava/lang/Throwable;"),
)

@Suppress("unused")
val c2FilterUiTestPatch = bytecodePatch(
    name = "Connected2.me — Normal vs Filterli Shuffle v4",
    description = "A/B compare normal and filtered Shuffle HTTP, status, parameters, user list and local profile field availability. No tokens or profiles.",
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
        val filter = FilterApply.method
        val call = filter.getInstruction<ReferenceInstruction>(0)
        val ref = call.reference as? MethodReference
            ?: throw PatchException("C2: instruction 0 not a method reference")
        if (
            call.opcode != Opcode.INVOKE_STATIC ||
            ref.definingClass != "Lcom/connected2/ozzy/c2m/util/SharedPrefUtils;" ||
            ref.name != "getPlusAccount" ||
            ref.returnType != "Z" ||
            ref.parameterTypes.isNotEmpty()
        ) throw PatchException("C2: Plus read changed; refusing patch")
        val result = filter.getInstruction<OneRegisterInstruction>(1)
        val branch = filter.getInstruction<OneRegisterInstruction>(2)
        if (
            result.opcode != Opcode.MOVE_RESULT ||
            branch.opcode != Opcode.IF_NEZ ||
            result.registerA != branch.registerA ||
            result.registerA > 15
        ) throw PatchException("C2: Plus UI gate changed; refusing patch")
        filter.replaceInstruction(1, "const/4 v${result.registerA}, 0x1")

        // callback onResponse has 2 locals v0,v1; p0=this, p1=Call, p2=Response.
        // On entry, only use v0/v1 and p1. Preserve p0,p2 for original method.
        // Show a safe dialog for BOTH normal /b/shuffle and /b/shuffle_filter.
        val response = ShuffleResponse.method
        if (
            response.getInstruction<Instruction>(0).opcode != Opcode.INVOKE_VIRTUAL ||
            response.getInstruction<Instruction>(1).opcode != Opcode.MOVE_RESULT
        ) throw PatchException("C2: shuffle response callback changed")
        response.addInstructions(
            0,
            """
                invoke-interface {p1}, Lretrofit2/Call;->request()Lokhttp3/Request;
                move-result-object p1
                invoke-virtual {p1}, Lokhttp3/Request;->url()Lokhttp3/HttpUrl;
                move-result-object p1
                invoke-virtual {p1}, Lokhttp3/HttpUrl;->encodedPath()Ljava/lang/String;
                move-result-object v0
                const-string v1, "/b/shuffle"
                invoke-virtual {v0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
                move-result v1
                if-eqz v1, :probe_end

                new-instance v1, Ljava/lang/StringBuilder;
                invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
                invoke-virtual {v1, v0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                move-result-object v0
                const-string v1, "\nHTTP "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {p2}, Lretrofit2/Response;->code()I
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

                const-string v1, "\nGender: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "gender"
                invoke-virtual {p1, v1}, Lokhttp3/HttpUrl;->queryParameter(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v1, "\nMin age: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "age_start"
                invoke-virtual {p1, v1}, Lokhttp3/HttpUrl;->queryParameter(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v1, " | Max age: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "age_stop"
                invoke-virtual {p1, v1}, Lokhttp3/HttpUrl;->queryParameter(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v1, "\nCountry: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "country"
                invoke-virtual {p1, v1}, Lokhttp3/HttpUrl;->queryParameter(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v1, " | Region: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "region"
                invoke-virtual {p1, v1}, Lokhttp3/HttpUrl;->queryParameter(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v1, "\nJSON result: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {p2}, Lretrofit2/Response;->body()Ljava/lang/Object;
                move-result-object p1
                instance-of v1, p1, Lorg/json/JSONObject;
                if-eqz v1, :probe_no_json
                check-cast p1, Lorg/json/JSONObject;

                const-string v1, "result"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->optString(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, " | status: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "status"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->optString(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                const-string v1, "\nJSON count: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "count"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                if-eqz v1, :probe_missing_count
                const-string v1, "count"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->optInt(Ljava/lang/String;)I
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
                goto :probe_count_done
                :probe_missing_count
                const-string v1, "MISSING"
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                :probe_count_done
                const-string v1, " | users: "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "online_users"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->optJSONArray(Ljava/lang/String;)Lorg/json/JSONArray;
                move-result-object p1
                if-eqz p1, :probe_users_missing
                invoke-virtual {p1}, Lorg/json/JSONArray;->length()I
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
                const/4 v1, 0x0
                invoke-virtual {p1, v1}, Lorg/json/JSONArray;->optJSONObject(I)Lorg/json/JSONObject;
                move-result-object p1
                if-eqz p1, :probe_show
                const-string v1, "\nFirst profile field presence (1=yes):"
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "\nNick "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "nick"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "  Bio "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "bio"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "  Tags "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "tags"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "  Idle "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "idle"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "\nAge "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "age"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "  Gender "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "gender"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "  Country "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "country"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                const-string v1, "  City "
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                const-string v1, "city"
                invoke-virtual {p1, v1}, Lorg/json/JSONObject;->has(Ljava/lang/String;)Z
                move-result v1
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
                goto :probe_show
                :probe_users_missing
                const-string v1, "MISSING"
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                goto :probe_show

                :probe_no_json
                const-string v1, "not JSONObject"
                invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

                :probe_show
                new-instance p1, Landroid/app/AlertDialog${'$'}Builder;
                iget-object v1, p0, $CALLBACK->a:$FRAGMENT
                invoke-virtual {v1}, Landroidx/fragment/app/Fragment;->L1()Landroidx/fragment/app/r;
                move-result-object v1
                invoke-direct {p1, v1}, Landroid/app/AlertDialog${'$'}Builder;-><init>(Landroid/content/Context;)V
                const-string v1, "C2 Shuffle A/B Diagnostic"
                invoke-virtual {p1, v1}, Landroid/app/AlertDialog${'$'}Builder;->setTitle(Ljava/lang/CharSequence;)Landroid/app/AlertDialog${'$'}Builder;
                invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
                move-result-object v1
                invoke-virtual {p1, v1}, Landroid/app/AlertDialog${'$'}Builder;->setMessage(Ljava/lang/CharSequence;)Landroid/app/AlertDialog${'$'}Builder;
                const-string v1, "OK"
                const/4 v0, 0x0
                invoke-virtual {p1, v1, v0}, Landroid/app/AlertDialog${'$'}Builder;->setPositiveButton(Ljava/lang/CharSequence;Landroid/content/DialogInterface${'$'}OnClickListener;)Landroid/app/AlertDialog${'$'}Builder;
                invoke-virtual {p1}, Landroid/app/AlertDialog${'$'}Builder;->show()Landroid/app/AlertDialog;
                move-result-object v0

                :probe_end
            """.trimIndent(),
        )

        val failure = ShuffleFailure.method
        if (failure.getInstruction<Instruction>(8).opcode != Opcode.RETURN_VOID)
            throw PatchException("C2: network failure callback changed")
        failure.addInstructions(
            8,
            """
                iget-object p1, p0, $CALLBACK->a:$FRAGMENT
                invoke-virtual {p1}, Landroidx/fragment/app/Fragment;->L1()Landroidx/fragment/app/r;
                move-result-object p1
                const-string p2, "C2: network failure, saved filter cleared"
                const/4 p0, 0x0
                invoke-static {p1, p2, p0}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;
                move-result-object p0
                invoke-virtual {p0}, Landroid/widget/Toast;->show()V
            """.trimIndent(),
        )
    }
}

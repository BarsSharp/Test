/*
 * Connected2.me v3.397 — optional LOCAL keyword filter.
 *
 * Applies only to user objects the app has ALREADY received over the
 * normal /b/shuffle request. It cannot infer age/gender/location or
 * unlock the server's Plus endpoint.
 *
 * Keyword is a Morphe patch option configured before patching.
 * The patch inserts code in g.c4(JSONObject) BEFORE the stock parser.
 * This reduces JSON online_users to matches on nick, bio or tags.
 */
package app.template.patches.connected2

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import java.util.Locale

private object C2ShuffleJsonParser : Fingerprint(
    definingClass = "Lcom/connected2/ozzy/c2m/screen/main/shuffle/g;",
    name = "c4",
    returnType = "V",
    parameters = listOf("Lorg/json/JSONObject;"),
)

@Suppress("unused")
val c2LocalKeywordPatch = bytecodePatch(
    name = "Connected2.me — Local nick/bio/tags keyword filter",
    description = "Optional: show only Shuffle profiles whose nickname, bio or tags contain the keyword. Does NOT filter by real age, gender or location.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "Connected2.me",
            packageName = "com.connected2.ozzy.c2m",
            targets = listOf(AppTarget(version = "3.397")),
        ),
    )
    val searchKeyword = stringOption(
        key = "keyword",
        default = "",
        title = "Yerel filtre anahtar kelimesi",
        description = "Kullanici adi, biyografi veya etiketinde aranacak kelime. Sadece normal Shuffle sonucunda calisir; Plus yas/cinsiyet filtresi degildir.",
        required = true,
    )

    execute {
        val keyword = searchKeyword.value?.trim()?.lowercase(Locale.ROOT)
            ?: throw PatchException("C2: keyword is required")
        if (keyword.isEmpty()) throw PatchException("C2: set a non-empty local keyword in patch options")
        if (keyword.length > 60) throw PatchException("C2: local keyword must be 60 characters or less")
        if (keyword.any { it == '\n' || it == '\r' || it == '\u0000' }) {
            throw PatchException("C2: invalid newline/control in keyword")
        }
        // Code generator must escape the input before embedding into Dalvik smali.
        val quotedKeyword = keyword.replace("\\", "\\\\").replace("\"", "\\\"")

        val method = C2ShuffleJsonParser.method
        if (method.getInstruction<Instruction>(0).opcode != Opcode.CONST_STRING)
            throw PatchException("C2: unexpected JSON parser body; no local filter injected")

        // Verified: clean v3.397 g.c4 has 13 registers and 2 parameter registers:
        // locals v0-v10; p0=v11, p1=v12. Never mutate the input on API errors.
        method.addInstructions(
            0,
            """
                const-string v0, "online_users"
                invoke-virtual {p1, v0}, Lorg/json/JSONObject;->optJSONArray(Ljava/lang/String;)Lorg/json/JSONArray;
                move-result-object v1
                if-eqz v1, :local_end
                new-instance v2, Lorg/json/JSONArray;
                invoke-direct {v2}, Lorg/json/JSONArray;-><init>()V
                const/4 v3, 0x0
                const-string v6, "$quotedKeyword"
                sget-object v10, Ljava/util/Locale;->ROOT:Ljava/util/Locale;
                :local_loop
                invoke-virtual {v1}, Lorg/json/JSONArray;->length()I
                move-result v7
                if-ge v3, v7, :local_done
                invoke-virtual {v1, v3}, Lorg/json/JSONArray;->optJSONObject(I)Lorg/json/JSONObject;
                move-result-object v4
                if-eqz v4, :local_next

                const-string v5, "nick"
                invoke-virtual {v4, v5}, Lorg/json/JSONObject;->optString(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v5
                invoke-virtual {v5, v10}, Ljava/lang/String;->toLowerCase(Ljava/util/Locale;)Ljava/lang/String;
                move-result-object v5
                invoke-virtual {v5, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v7
                if-nez v7, :local_keep

                const-string v5, "bio"
                invoke-virtual {v4, v5}, Lorg/json/JSONObject;->optString(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v5
                invoke-virtual {v5, v10}, Ljava/lang/String;->toLowerCase(Ljava/util/Locale;)Ljava/lang/String;
                move-result-object v5
                invoke-virtual {v5, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v7
                if-nez v7, :local_keep

                const-string v5, "tags"
                invoke-virtual {v4, v5}, Lorg/json/JSONObject;->optJSONArray(Ljava/lang/String;)Lorg/json/JSONArray;
                move-result-object v5
                if-eqz v5, :local_next
                invoke-virtual {v5}, Lorg/json/JSONArray;->toString()Ljava/lang/String;
                move-result-object v5
                invoke-virtual {v5, v10}, Ljava/lang/String;->toLowerCase(Ljava/util/Locale;)Ljava/lang/String;
                move-result-object v5
                invoke-virtual {v5, v6}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v7
                if-eqz v7, :local_next

                :local_keep
                invoke-virtual {v2, v4}, Lorg/json/JSONArray;->put(Ljava/lang/Object;)Lorg/json/JSONArray;
                move-result-object v5

                :local_next
                add-int/lit8 v3, v3, 0x1
                goto :local_loop

                :local_done
                const-string v0, "online_users"
                invoke-virtual {p1, v0, v2}, Lorg/json/JSONObject;->put(Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
                move-result-object v5
                invoke-virtual {v2}, Lorg/json/JSONArray;->length()I
                move-result v0
                const-string v5, "count"
                invoke-virtual {p1, v5, v0}, Lorg/json/JSONObject;->put(Ljava/lang/String;I)Lorg/json/JSONObject;
                move-result-object v5
                if-nez v0, :local_end
                iget-object v9, p0, Lcom/connected2/ozzy/c2m/screen/main/shuffle/g;->C0:Ljava/util/ArrayList;
                invoke-virtual {v9}, Ljava/util/ArrayList;->clear()V
                :local_end
            """.trimIndent(),
        )
    }
}

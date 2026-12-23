package cc.dinnerparty.compose.data.repo

import android.content.Context
import cc.dinnerparty.compose.data.journey.ShareDraft
import com.google.gson.Gson

internal class ShareDraftRepo(context: Context, userId: String?, entryId: String) {
    private val prefs = context.getSharedPreferences("journey_shares", Context.MODE_PRIVATE)
    private val slot = userId?.takeIf { it.isNotBlank() }?.let { "$it/$entryId" }
    private val gson = Gson()

    fun read(): ShareDraft? {
        val saved = slot?.let { prefs.getString(it, null) } ?: return null
        return gson.fromJson(saved, ShareDraft::class.java)
    }

    fun save(draft: ShareDraft) {
        if (slot == null || draft.result == null) return
        prefs.edit().putString(slot, gson.toJson(draft)).apply()
    }

    fun remove() {
        if (slot != null) prefs.edit().remove(slot).apply()
    }
}

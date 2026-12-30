package id.universal.keyboard.data

import id.universal.keyboard.core.TextIntegrity
import org.json.JSONArray
import org.json.JSONObject

sealed interface SaveResult {
    data class Saved(val id: Long) : SaveResult
    data class Duplicate(val existingId: Long) : SaveResult
    data class Rejected(val reason: String) : SaveResult
}

class ClipboardRepository(private val dao: ClipboardDao) {
    suspend fun save(text: String, title: String? = null, category: String = "Umum"): SaveResult {
        if (text.isEmpty()) return SaveResult.Rejected("Clipboard kosong")
        if (TextIntegrity.isTooLarge(text)) {
            return SaveResult.Rejected(
                "Teks ${TextIntegrity.humanSize(TextIntegrity.byteSize(text))} melebihi batas 5 MB"
            )
        }
        val sha = TextIntegrity.sha256(text)
        dao.byHash(sha)?.let { existing ->
            dao.update(existing.copy(updatedAt = System.currentTimeMillis()))
            return SaveResult.Duplicate(existing.id)
        }
        return try {
            val id = dao.insert(ClipboardEntity.fromText(text, title, category))
            if (id == -1L) {
                val existing = dao.byHash(sha)
                if (existing != null) SaveResult.Duplicate(existing.id)
                else SaveResult.Rejected("Gagal menyimpan ke database")
            } else SaveResult.Saved(id)
        } catch (e: Exception) {
            SaveResult.Rejected("Database error: ${e.message ?: "tidak diketahui"}")
        }
    }

    suspend fun verifyIntegrity(item: ClipboardEntity): Boolean =
        TextIntegrity.verify(item.body, item.sha256)

    fun exportJson(items: List<ClipboardEntity>, macros: List<MacroEntity>): String {
        val root = JSONObject()
        root.put("app", "UniversalKeyboard")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("clipboard", JSONArray().apply {
            items.forEach { i ->
                put(JSONObject().apply {
                    put("title", i.title); put("body", i.body); put("sha256", i.sha256)
                    put("category", i.category); put("pinned", i.pinned); put("favorite", i.favorite)
                    put("createdAt", i.createdAt)
                })
            }
        })
        root.put("macros", JSONArray().apply {
            macros.forEach { m ->
                put(JSONObject().apply {
                    put("name", m.name); put("body", m.body); put("category", m.category)
                })
            }
        })
        return root.toString(2)
    }

    /** Returns (clipboardImported, macrosImported, skippedCorrupt). */
    suspend fun importJson(json: String, macroDao: MacroDao): Triple<Int, Int, Int> {
        val root = JSONObject(json)
        var clips = 0; var macros = 0; var skipped = 0
        val clipArr = root.optJSONArray("clipboard") ?: JSONArray()
        for (i in 0 until clipArr.length()) {
            val o = clipArr.optJSONObject(i) ?: continue
            val body = o.optString("body")
            val sha = o.optString("sha256")
            if (body.isEmpty() || (sha.isNotEmpty() && !TextIntegrity.verify(body, sha))) {
                skipped++; continue
            }
            when (save(body, o.optString("title").ifBlank { null }, o.optString("category", "Umum"))) {
                is SaveResult.Saved -> clips++
                is SaveResult.Duplicate -> skipped++
                is SaveResult.Rejected -> skipped++
            }
        }
        val macroArr = root.optJSONArray("macros") ?: JSONArray()
        for (i in 0 until macroArr.length()) {
            val o = macroArr.optJSONObject(i) ?: continue
            val name = o.optString("name"); val body = o.optString("body")
            if (name.isBlank() || body.isEmpty()) { skipped++; continue }
            macroDao.insert(MacroEntity(name = name, body = body, category = o.optString("category", "Umum")))
            macros++
        }
        return Triple(clips, macros, skipped)
    }
}

package com.vault.core.security

import com.vault.core.model.Document
import org.json.JSONArray
import org.json.JSONObject

class MetadataCrypto(private val keys: KeyManager) {
    private val aead
        get() = keys.aead("metadata")

    fun seal(context: String, value: String): ByteArray =
        aead.encrypt(value.toByteArray(Charsets.UTF_8), "vault.metadata.v1/$context".toByteArray())

    fun open(context: String, value: ByteArray): String =
        aead.decrypt(value, "vault.metadata.v1/$context".toByteArray()).toString(Charsets.UTF_8)

    fun document(doc: Document): ByteArray =
        seal(
            "document/${doc.id}",
            JSONObject()
                .put("title", doc.title)
                .put("filename", doc.originalFilename)
                .put("tags", JSONArray(doc.tags))
                .toString(),
        )

    fun readDocument(id: String, value: ByteArray): DocumentText {
        val json = JSONObject(open("document/$id", value))
        val tags = json.getJSONArray("tags")
        return DocumentText(
            json.getString("title"),
            json.getString("filename"),
            (0 until tags.length()).map { tags.getString(it) },
        )
    }
}

data class DocumentText(val title: String, val filename: String, val tags: List<String>)

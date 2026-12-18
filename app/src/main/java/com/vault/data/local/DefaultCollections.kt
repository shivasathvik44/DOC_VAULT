package com.vault.data.local

import com.vault.core.model.CardColor
import com.vault.core.model.Collection
import com.vault.core.model.OTHER_COLLECTION_ID
import com.vault.core.model.VaultIcon

/** Organization templates only. Normal initialization never constructs fictional documents. */
object DefaultCollections {
    fun create(now: Long): List<Collection> {
        val result = mutableListOf<Collection>()
        fun add(
            id: String,
            name: String,
            parent: String? = null,
            icon: VaultIcon = VaultIcon.Folder,
            color: CardColor = CardColor.Sage,
        ) {
            result +=
                Collection(
                    id,
                    name,
                    parent,
                    icon,
                    color,
                    result.count { it.parentCollectionId == parent },
                    now,
                    now,
                )
        }
        add("identity", "Identity", icon = VaultIcon.Identity)
        add("education", "Education", icon = VaultIcon.Education, color = CardColor.Sand)
        add("vehicle", "Vehicle", icon = VaultIcon.Vehicle, color = CardColor.Blue)
        add("travel", "Travel", icon = VaultIcon.Travel, color = CardColor.Lavender)
        add("financial", "Financial", icon = VaultIcon.Finance, color = CardColor.Sand)
        add("medical", "Medical", icon = VaultIcon.Medical, color = CardColor.Rose)
        add("employment", "Employment", icon = VaultIcon.Work, color = CardColor.Blue)
        add("property", "Property", icon = VaultIcon.Property, color = CardColor.Slate)
        add(OTHER_COLLECTION_ID, "Other Documents", color = CardColor.Lavender)
        add("btech", "B.Tech", "education", VaultIcon.Education, CardColor.Sand)
        add("intermediate", "12th / Intermediate", "education", VaultIcon.Education, CardColor.Sand)
        add("ssc", "10th / SSC", "education", VaultIcon.Education, CardColor.Sand)
        add("other-education", "Other Education", "education", VaultIcon.Education, CardColor.Sand)
        add("semesters", "Semester Marks Memos", "btech", VaultIcon.Education, CardColor.Sand)
        return result
    }
}

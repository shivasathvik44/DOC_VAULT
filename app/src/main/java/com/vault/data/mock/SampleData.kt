package com.vault.data.mock

import com.vault.core.model.*
import com.vault.core.model.Collection

/** Titles describe document types; all previews and records are explicitly fictional. */
object SampleData {
    private const val epoch = 1798588800000L

    fun snapshot(): VaultSnapshot {
        val collections = mutableListOf<Collection>()
        fun add(
            id: String,
            name: String,
            parent: String? = null,
            icon: VaultIcon = VaultIcon.Folder,
            color: CardColor = CardColor.Sage,
        ) {
            collections +=
                Collection(
                    id,
                    name,
                    parent,
                    icon,
                    color,
                    collections.count { it.parentCollectionId == parent },
                    epoch,
                    epoch,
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
        add(
            OTHER_COLLECTION_ID,
            "Other Documents",
            icon = VaultIcon.Folder,
            color = CardColor.Lavender,
        )
        add("btech", "B.Tech", "education", VaultIcon.Education, CardColor.Sand)
        add("intermediate", "12th / Intermediate", "education", VaultIcon.Education, CardColor.Sand)
        add("ssc", "10th / SSC", "education", VaultIcon.Education, CardColor.Sand)
        add("other-education", "Other Education", "education", VaultIcon.Education, CardColor.Sand)
        add("semesters", "Semester Marks Memos", "btech", VaultIcon.Education, CardColor.Sand)
        add("btech-other", "Other Certificates", "btech")
        add("inter-other", "Other Certificates", "intermediate")
        add("ssc-other", "Other Certificates", "ssc")
        add("letters", "Letters", OTHER_COLLECTION_ID, VaultIcon.Letter, CardColor.Lavender)
        add("receipts", "Receipts", OTHER_COLLECTION_ID, VaultIcon.Document, CardColor.Slate)
        val docs = mutableListOf<Document>()
        fun doc(
            id: String,
            title: String,
            parent: String,
            color: CardColor,
            icon: VaultIcon,
            pin: Boolean = false,
            pages: Int = 1,
        ) {
            val ts = epoch + docs.size * 60_000L
            docs +=
                Document(
                    id,
                    title,
                    parent,
                    originalFilename = "fictional-$id.pdf",
                    fileSize = pages * 148_000L,
                    pageCount = pages,
                    cardColor = color,
                    cardIcon = icon,
                    isPinned = pin,
                    walletPosition = docs.count { it.isPinned },
                    createdAt = ts,
                    modifiedAt = ts,
                    tags = listOf("fictional", "sample"),
                )
        }
        doc("aadhaar", "Aadhaar Card", "identity", CardColor.Sage, VaultIcon.Identity, true, 2)
        doc("pan", "PAN Card", "identity", CardColor.Slate, VaultIcon.Identity)
        doc("voter", "Voter ID", "identity", CardColor.Sage, VaultIcon.Identity)
        doc("degree", "Degree Certificate", "btech", CardColor.Sand, VaultIcon.Education, true)
        doc("provisional", "Provisional Certificate", "btech", CardColor.Sand, VaultIcon.Education)
        doc(
            "consolidated",
            "Consolidated Marks Memo",
            "btech",
            CardColor.Sand,
            VaultIcon.Education,
            pages = 4,
        )
        doc("transfer", "Transfer Certificate", "btech", CardColor.Sand, VaultIcon.Education)
        for (semester in 1..8) doc(
            "semester-$semester",
            "Semester $semester",
            "semesters",
            CardColor.Sand,
            VaultIcon.Education,
        )
        doc("inter-marks", "Marks Memo", "intermediate", CardColor.Sand, VaultIcon.Education)
        doc(
            "inter-transfer",
            "Transfer Certificate",
            "intermediate",
            CardColor.Sand,
            VaultIcon.Education,
        )
        doc("ssc-marks", "Marks Memo", "ssc", CardColor.Sand, VaultIcon.Education)
        doc("insurance", "Vehicle Insurance", "vehicle", CardColor.Blue, VaultIcon.Vehicle, true, 3)
        doc(
            "itinerary",
            "Travel Itinerary",
            "travel",
            CardColor.Lavender,
            VaultIcon.Travel,
            true,
            2,
        )
        doc(
            "welcome",
            "A letter to tomorrow",
            "letters",
            CardColor.Rose,
            VaultIcon.Letter,
            pages = 2,
        )
        return VaultSnapshot(docs, collections)
    }
}

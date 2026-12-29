package com.app.mealflow.core.network

import kotlinx.serialization.Serializable

/**
 * Gifts and occasions. A campaign is one occasion with one item, one supplier and one delivery date; the company sees the price it
 * pays and never the platform's margin, so nothing here carries a margin field.
 */
@Serializable
data class GiftCampaignDto(
    val id: String,
    val occasion: String,
    val occasionLabel: String? = null,
    val itemName: String,
    val itemDescription: String? = null,
    val imageUrl: String? = null,
    val quantityPerRecipient: Int = 1,
    val recipientCount: Int = 0,
    val totalQuantity: Int = 0,
    val deliveryDate: String = "",
    val recipientScope: String = "ALL",
    val departmentId: String? = null,
    val departmentName: String? = null,
    val status: String = "DRAFT",
    val supplierVendorId: String? = null,
    val supplierName: String? = null,
    val approvedTotal: Double? = null,
    val settlementId: String? = null,
    val handedOut: Int = 0,
    val remaining: Int = 0,
    val reminderDueAt: String? = null,
    val reminderSentAt: String? = null,
    val createdAt: String? = null,
    val approvedAt: String? = null,
    val receivedAt: String? = null,
    val completedAt: String? = null,
    val quotes: List<GiftQuoteDto> = emptyList(),
    val events: List<GiftEventDto> = emptyList(),
) {
    /** The quote still open for a decision, if there is one. */
    val openQuote: GiftQuoteDto? get() = quotes.lastOrNull { it.status == "PROPOSED" }
    val approvedQuote: GiftQuoteDto? get() = quotes.lastOrNull { it.status == "APPROVED" }
}

@Serializable
data class GiftQuoteDto(
    val id: String,
    val version: Int = 1,
    val supplierVendorId: String? = null,
    val supplierName: String? = null,
    val unitPrice: Double = 0.0,
    val total: Double = 0.0,
    val promisedDate: String = "",
    val note: String? = null,
    val status: String = "PROPOSED",
    val proposedAt: String? = null,
    val decidedAt: String? = null,
)

@Serializable
data class GiftEventDto(val from: String? = null, val to: String = "", val note: String? = null, val at: String? = null)

@Serializable
data class GiftSupplierDto(val id: String, val name: String)

@Serializable
data class GiftRecipientDto(
    val employeeId: String,
    val employeeName: String,
    val department: String? = null,
    val quantity: Int = 1,
    val handedOut: Boolean = false,
    val handedOutAt: String? = null,
    val note: String? = null,
)

/** What an employee sees: the gifts they are entitled to. */
@Serializable
data class GiftMineDto(
    val campaignId: String,
    val occasion: String,
    val occasionLabel: String? = null,
    val itemName: String,
    val itemDescription: String? = null,
    val imageUrl: String? = null,
    val quantity: Int = 1,
    val deliveryDate: String = "",
    val status: String = "",
    val handedOut: Boolean = false,
    val handedOutAt: String? = null,
)

@Serializable
data class GiftCreateRequest(
    val occasion: String,
    val occasionLabel: String? = null,
    val itemName: String,
    val itemDescription: String? = null,
    val imageUrl: String? = null,
    val quantityPerRecipient: Int = 1,
    val deliveryDate: String,
    val recipientScope: String,
    val departmentId: String? = null,
    val recipientIds: List<String>? = null,
    val reminderLeadDays: Int? = null,
    val idempotencyKey: String? = null,
)

@Serializable
data class GiftQuoteRequest(val supplierVendorId: String, val unitPrice: Double, val promisedDate: String, val note: String? = null)

@Serializable
data class GiftHandoutRequest(val employeeId: String, val quantity: Int? = null, val note: String? = null)

@Serializable
data class GiftReasonRequest(val reason: String? = null)

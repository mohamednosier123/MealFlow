package com.app.mealflow.core.data

import com.app.mealflow.core.network.ApiService
import com.app.mealflow.core.network.GiftCampaignDto
import com.app.mealflow.core.network.GiftCreateRequest
import com.app.mealflow.core.network.GiftHandoutRequest
import com.app.mealflow.core.network.GiftQuoteRequest
import com.app.mealflow.core.network.GiftReasonRequest
import com.app.mealflow.core.network.GiftRecipientDto
import com.app.mealflow.core.network.GiftSupplierDto
import java.util.UUID

/** Gifts and occasions: campaigns, one supplier's quote, the hand-over list, and the gifts an employee is entitled to. */
class GiftRepository(private val api: ApiService) {

    suspend fun campaigns(status: String? = null): List<GiftCampaignDto> = api.giftCampaigns(status?.ifBlank { null })

    suspend fun campaign(id: String): GiftCampaignDto = api.giftCampaign(id)

    /** The key makes a retry after a dropped connection create one campaign, not two. */
    suspend fun create(
        occasion: String,
        occasionLabel: String?,
        itemName: String,
        itemDescription: String?,
        quantityPerRecipient: Int,
        deliveryDate: String,
        recipientScope: String,
        departmentId: String?,
        reminderLeadDays: Int?,
    ): GiftCampaignDto = api.createGiftCampaign(
        GiftCreateRequest(
            occasion = occasion,
            occasionLabel = occasionLabel?.ifBlank { null },
            itemName = itemName.trim(),
            itemDescription = itemDescription?.ifBlank { null },
            quantityPerRecipient = quantityPerRecipient,
            deliveryDate = deliveryDate,
            recipientScope = recipientScope,
            departmentId = departmentId?.ifBlank { null },
            reminderLeadDays = reminderLeadDays,
            idempotencyKey = UUID.randomUUID().toString(),
        ),
    )

    suspend fun suppliers(): List<GiftSupplierDto> = api.giftSuppliers()

    suspend fun quote(id: String, supplierVendorId: String, unitPrice: Double, promisedDate: String, note: String?): GiftCampaignDto =
        api.quoteGiftCampaign(id, GiftQuoteRequest(supplierVendorId, unitPrice, promisedDate, note?.ifBlank { null }))

    /** The coordinator picks one supplier's offer; the administrator approves the price afterwards. */
    suspend fun select(campaignId: String, quoteId: String) = api.selectGiftQuote(campaignId, quoteId)

    suspend fun approve(id: String, quoteId: String): GiftCampaignDto = api.approveGiftQuote(id, quoteId)

    suspend fun decline(id: String, quoteId: String, reason: String?): GiftCampaignDto =
        api.declineGiftQuote(id, quoteId, GiftReasonRequest(reason?.ifBlank { null }))

    suspend fun receive(id: String): GiftCampaignDto = api.receiveGiftCampaign(id)

    suspend fun cancel(id: String, reason: String?): GiftCampaignDto = api.cancelGiftCampaign(id, GiftReasonRequest(reason?.ifBlank { null }))

    suspend fun recipients(id: String): List<GiftRecipientDto> = api.giftRecipients(id)

    suspend fun handOut(id: String, employeeId: String, quantity: Int?, note: String?): GiftCampaignDto =
        api.recordGiftHandout(id, GiftHandoutRequest(employeeId, quantity, note?.ifBlank { null }))

    suspend fun undoHandOut(id: String, employeeId: String): GiftCampaignDto = api.undoGiftHandout(id, employeeId)

    suspend fun mine() = api.myGifts()
}

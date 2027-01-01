package com.app.mealflow.core.network

import kotlinx.serialization.Serializable

@Serializable data class MaintenanceEventDto(val from: String? = null, val to: String, val at: String, val note: String? = null)

@Serializable data class MaintenanceRequestDto(
    val id: String, val title: String, val description: String? = null, val photoUrl: String? = null,
    val locationId: String? = null, val locationName: String? = null, val locationNote: String? = null,
    val vendorId: String? = null, val vendorName: String? = null, val status: String = "REQUESTED",
    val urgency: String = "NORMAL", val quoteAmount: Double? = null, val quoteNote: String? = null,
    val scheduledAt: String? = null, val completedAt: String? = null, val completionPhotoUrl: String? = null,
    val paidAt: String? = null, val rejectReason: String? = null, val createdAt: String = "",
    /** What the visit costs on its own, when the workshop declared it. */
    val inspectionFee: Double? = null,
    val mine: Boolean = false,
    /** Who closed the job and when: the company administrator or the person who raised it, once, and it stays on record. */
    val confirmedBy: String? = null, val confirmedByName: String? = null, val confirmedAt: String? = null,
    val events: List<MaintenanceEventDto> = emptyList(),
    val offers: List<MaintenanceOfferDto> = emptyList(),
)

/** One vendor's own price for the job, as he sent it. The company side only reads these. */
@Serializable data class MaintenanceOfferDto(
    val id: String, val vendorId: String, val vendorName: String? = null,
    val amount: Double? = null, val note: String? = null, val status: String = "INVITED",
)

@Serializable data class MaintenanceCreateRequest(
    val title: String, val description: String? = null, val photoUrl: String? = null,
    val locationId: String? = null, val locationNote: String? = null, val urgency: String? = null,
)
/** The coordinator picks a registered vendor and the visit date; the server keeps the date when a vendor declines. */
@Serializable data class MaintenanceAssignRequest(val vendorId: String, val visitAt: String)
@Serializable data class MaintenanceQuoteRequest(val amount: Double, val note: String? = null,
    /** Required on a second price, after the visit: why the first one no longer stands. */
    val reason: String? = null,
    /** The visit's own price, declared with the first offer. Null means the visit is free. */
    val inspectionFee: Double? = null)
@Serializable data class MaintenanceCompleteRequest(val photoUrl: String? = null)
@Serializable data class MaintenanceReasonRequest(val reason: String? = null)
